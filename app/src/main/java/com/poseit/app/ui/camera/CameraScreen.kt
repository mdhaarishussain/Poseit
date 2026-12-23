package com.poseit.app.ui.camera

import android.Manifest
import android.os.Build
import android.view.View
import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poseit.app.appContainer
import com.poseit.app.camera.Lens
import com.poseit.app.camera.SceneAspect
import com.poseit.app.input.HardwareKeys
import com.poseit.app.pose.coach.CaptureState
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.pose.match.HintKind
import com.poseit.app.ui.openAppSettings
import com.poseit.app.ui.theme.PoseitDarkTheme
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The camera: copy a pose, get coached, have the photo taken.
 *
 * @param initialPoseId null for the pose used last, or the first one
 * @param initialMirrored starts that pose flipped, as it was on its page
 */
@Composable
fun CameraScreen(initialPoseId: String?, initialMirrored: Boolean, onBack: () -> Unit, onOpenGallery: () -> Unit) = PoseitDarkTheme {
    val context = LocalContext.current
    val picture = remember(initialPoseId) { initialPoseId?.let(BuiltInPoses::byId) ?: BuiltInPoses.all.first() }
    CameraPermissionGate(picture, onBack) {
        KeepScreenOn()
        val vm: CameraViewModel = viewModel(
            factory = remember(initialPoseId, initialMirrored) { CameraViewModel.factory(context, initialPoseId, initialMirrored) },
        )
        LiveCamera(vm, onBack, onOpenGallery)
    }
}

/** The phone stands on a shelf and nobody touches it for minutes. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        val before = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = before }
    }
}

/** Connects the view model and the camera to [CameraContent]. */
@Composable
private fun LiveCamera(vm: CameraViewModel, onBack: () -> Unit, onOpenGallery: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val poses by vm.poses.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val coaching by vm.coaching.collectAsStateWithLifecycle()
    val countdown by vm.countdown.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val hasFlash by vm.hasFlash.collectAsStateWithLifecycle()
    val maxZoom by vm.maxZoom.collectAsStateWithLifecycle()
    val exposureRange by vm.exposureRange.collectAsStateWithLifecycle()
    // The lens in use, which is the other one when the wanted one doesn't exist. The preview is mirrored by this one.
    val lens by vm.camera.lens.collectAsStateWithLifecycle()
    val aboutToShoot by remember(vm) { vm.capture.map { it.isAutomatic }.distinctUntilChanged() }.collectAsStateWithLifecycle(false)
    val frames = CameraFrames(
        live = vm.live.collectAsStateWithLifecycle(),
        transform = vm.transform.collectAsStateWithLifecycle(),
        tilt = vm.tilt.collectAsStateWithLifecycle(),
        score = vm.scorePercent.collectAsStateWithLifecycle(),
        capture = vm.capture.collectAsStateWithLifecycle(),
    ).let { remember(vm) { it } }

    val snackbar = remember { SnackbarHostState() }
    fun showMessage(text: String, action: String? = null, onAction: () -> Unit = {}) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(text, action, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) onAction()
        }
    }

    // ---- saving photos on Android 9 and older needs a permission
    var shootWhenAllowed by remember { mutableStateOf(false) }
    val (storage, requestStorage) = rememberPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) { granted ->
        if (granted && shootWhenAllowed) vm.onShutterPressed()
        if (!granted) showMessage("Photos can't be saved without storage access")
        shootWhenAllowed = false
    }
    fun askStorage(thenShoot: Boolean) {
        if (storage.deniedForGood) {
            showMessage("Allow storage access to save photos", "Open settings") { context.openAppSettings() }
        } else {
            shootWhenAllowed = thenShoot
            requestStorage()
        }
    }
    LaunchedEffect(Unit) { if (context.needsLegacyStoragePermission() && !storage.askedBefore) askStorage(thenShoot = false) }

    // ---- the shutter: on screen, or a volume key (also a selfie stick or remote)
    var takenByHand by rememberTakenByHand(ui)
    fun shoot(byHand: Boolean) {
        if (session == null && context.needsLegacyStoragePermission()) {
            askStorage(thenShoot = true)
        } else {
            takenByHand = byHand && session == null && ui.timer == TimerOption.Off
            vm.onShutterPressed()
        }
    }

    ActiveWhileResumed(vm, lifecycleOwner)

    val flash = remember { Animatable(0f) }
    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                CameraEvent.Flash -> launch {
                    flash.snapTo(0.85f)
                    flash.animateTo(0f, tween(durationMillis = 280, easing = LinearOutSlowInEasing))
                }
                is CameraEvent.Message -> showMessage(event.text)
                CameraEvent.RequestStoragePermission -> askStorage(thenShoot = true)
                // The photo itself shows it was saved: in the review, or beside the shutter during a photoshoot.
                is CameraEvent.PhotoSaved -> Unit
            }
        }
    }

    // ---- the camera itself
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var attempt by remember { mutableIntStateOf(0) }
    CameraBinding(vm, previewView, lifecycleOwner, ui.lens, ui.aspect, attempt)

    // Null until the settings are read, so the card doesn't flash up for someone who has seen it.
    val tipSeen by produceState<Boolean?>(null) { context.appContainer.settingsRepository.settings.collect { value = it.cameraTipSeen } }

    val showTip = tipSeen == false && ui.hasPose && ui.cameraError == null
    val volumeKey by rememberUpdatedState {
        when {
            ui.review != null -> vm.closeReview()
            // The card lies over the shutter.
            !showTip -> shoot(byHand = false)
        }
    }
    LaunchedEffect(Unit) { HardwareKeys.shutter.collect { volumeKey() } }

    val currentBack by rememberUpdatedState(onBack)
    val currentGallery by rememberUpdatedState(onOpenGallery)
    val currentShoot by rememberUpdatedState(::shoot)
    val currentAskStorage by rememberUpdatedState(::askStorage)
    val actions = remember(vm, previewView) {
        CameraActions(
            back = { currentBack() },
            openPhotos = { currentGallery() },
            shutter = { currentShoot(true) },
            flipLens = vm::flipLens,
            cycleFlash = vm::cycleFlash,
            setTimer = vm::setTimer,
            selectPose = vm::selectPose,
            setZoom = vm::setZoom,
            pinchZoom = vm::zoomBy,
            focus = { safely { vm.camera.focusAt(previewView, it.x, it.y) } },
            moveGuide = vm::updateTransform,
            fitGuide = { vm.setAutoFit(true) },
            flipPose = vm::togglePoseMirror,
            matchBackground = vm::toggleSceneLock,
            changeSettings = vm::updateSettings,
            setAudience = vm::setAudienceMode,
            setHandRaise = vm::setHandRaiseEnabled,
            setExposure = vm::setExposure,
            setAspect = vm::setAspect,
            dismissTip = { vm.updateSettings { it.copy(cameraTipSeen = true) } },
            allowStorage = { currentAskStorage(false) },
            retryCamera = { attempt++ },
            setPaused = { vm.setPaused(it) },
            keepPhoto = vm::closeReview,
            retakePhoto = vm::deleteReviewed,
            sharePhoto = { uri -> safely { context.startActivity(context.appContainer.photoRepository.shareIntent(uri)) } },
        )
    }

    CameraContent(
        state = CameraScreenState(
            ui = ui,
            settings = settings,
            poses = poses,
            favorites = favorites,
            coaching = coaching,
            matched = aboutToShoot || coaching.hint?.kind == HintKind.PERFECT,
            countdown = countdown,
            session = session,
            mirrored = lens == Lens.FRONT,
            hasFlash = hasFlash,
            zoomRange = 1f..maxZoom.coerceAtLeast(1f),
            exposureRange = exposureRange,
            showTip = showTip,
            storageBlocked = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P && !storage.granted,
            handsFree = !takenByHand,
        ),
        frames = frames,
        actions = actions,
        snackbar = snackbar,
        flash = { flash.value },
    ) { AndroidView({ previewView }, Modifier.fillMaxSize()) }
}

/**
 * Whether the photo being taken or shown was taken with a finger on this phone, which then stays near it. Every photo
 * starts without: over as soon as nothing is taken or shown any more, whether it was kept, taken again or failed.
 */
@Composable
internal fun rememberTakenByHand(ui: CameraUiState): MutableState<Boolean> {
    val byHand = remember { mutableStateOf(false) }
    val over = !ui.capturing && ui.review == null
    LaunchedEffect(over) { if (over) byHand.value = false }
    return byHand
}

/** Stands in until the view model has a member of this name, which then wins. */
@Suppress("UNUSED_PARAMETER", "EXTENSION_SHADOWED_BY_MEMBER")
internal fun CameraViewModel.setPaused(paused: Boolean) = Unit

/** The pose matches and the photo comes by itself; a timer counts down whatever the pose is. */
private val CaptureState.isAutomatic: Boolean
    get() = this is CaptureState.Holding || (this is CaptureState.Countdown && !manual)

/** Coaching and the volume keys work only while the screen is in front. */
@Composable
private fun ActiveWhileResumed(vm: CameraViewModel, lifecycleOwner: LifecycleOwner) {
    DisposableEffect(lifecycleOwner, vm) {
        fun set(active: Boolean) {
            HardwareKeys.captureVolumeKeys = active
            vm.setActive(active)
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> set(true)
                Lifecycle.Event.ON_PAUSE -> set(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            set(false)
        }
    }
}

/**
 * Binds the camera once the preview has its final size, again when the lens, the shape or [attempt] changes, and lets go
 * of it when the screen leaves.
 */
@Composable
private fun CameraBinding(vm: CameraViewModel, previewView: PreviewView, lifecycleOwner: LifecycleOwner, lens: Lens, aspect: SceneAspect, attempt: Int) {
    LaunchedEffect(previewView, lifecycleOwner, lens, aspect, attempt) {
        previewView.awaitLayout(aspect.ratio)
        try {
            // Each binding tags its frames with its own shape: frames of the old binding may still arrive after a change.
            vm.camera.bind(lifecycleOwner, previewView, lens, aspect) { bitmap, timestampMs -> vm.onFrame(bitmap, timestampMs, aspect) }
            vm.onCameraBound()
            // Some phones finish opening the camera later: apply flash, zoom and brightness once more.
            delay(REAPPLY_DELAY_MILLIS)
            vm.onCameraBound()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            vm.onCameraError(e)
        }
    }
    DisposableEffect(previewView) { onDispose { safely { vm.camera.unbind() } } }
}

/** Waits (at most 0.8 s) until the view is laid out in the wanted shape. */
private suspend fun View.awaitLayout(ratio: Float) {
    withTimeoutOrNull(800L) {
        while (!(isLaidOut && width > 0 && height > 0 && abs(width.toFloat() / height - ratio) < 0.03f)) withFrameNanos { }
    }
}

private const val REAPPLY_DELAY_MILLIS = 600L
