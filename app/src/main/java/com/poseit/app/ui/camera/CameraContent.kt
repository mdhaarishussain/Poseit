package com.poseit.app.ui.camera

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.poseit.app.camera.DeviceTilt
import com.poseit.app.camera.SceneAspect
import com.poseit.app.data.AppSettings
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.coach.CaptureState
import com.poseit.app.pose.scene.OverlayTransform

/** What the camera screen shows and what changes only now and then; [CameraFrames] has what changes all the time. */
@Immutable
internal data class CameraScreenState(
    val ui: CameraUiState,
    val settings: AppSettings = AppSettings(),
    val poses: List<PoseTemplate> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val coaching: CoachingState = CoachingState(),
    /** The pose matches; the photo is about to be taken. */
    val matched: Boolean = false,
    val countdown: Int? = null,
    val session: SessionInfo? = null,
    /** The preview is a mirror (front camera), so the guide and the sample picture are flipped with it. */
    val mirrored: Boolean = false,
    val hasFlash: Boolean = false,
    val zoomRange: ClosedFloatingPointRange<Float> = 1f..1f,
    val exposureRange: IntRange = 0..0,
    /** The card that explains the camera the first time. */
    val showTip: Boolean = false,
    /** Android 9 and older: photos can't be saved until storage access is allowed. */
    val storageBlocked: Boolean = false,
    /** Nobody stands at the phone, so a photo that isn't touched is kept and the camera goes on. */
    val handsFree: Boolean = true,
) {
    /** Guide, sample picture and mirror image all show the same side, so copying is "do what you see". */
    val sampleMirrored: Boolean get() = ui.poseMirrored != mirrored
}

/** What changes with every camera frame. Only read these inside draw lambdas or effects, never while composing. */
@Stable
internal class CameraFrames(
    val live: State<LiveFrame>,
    val transform: State<OverlayTransform>,
    val tilt: State<DeviceTilt?>,
    val score: State<Int?>,
    val capture: State<CaptureState>,
)

/** What the camera screen can do. */
@Stable
internal class CameraActions(
    val back: () -> Unit = {},
    val openPhotos: () -> Unit = {},
    val shutter: () -> Unit = {},
    val flipLens: () -> Unit = {},
    val cycleFlash: () -> Unit = {},
    val setTimer: (TimerOption) -> Unit = {},
    val selectPose: (PoseTemplate?) -> Unit = {},
    val setZoom: (Float) -> Unit = {},
    val pinchZoom: (Float) -> Unit = {},
    val focus: (Offset) -> Unit = {},
    val moveGuide: ((OverlayTransform) -> OverlayTransform) -> Unit = {},
    val fitGuide: () -> Unit = {},
    val flipPose: () -> Unit = {},
    val matchBackground: () -> Unit = {},
    val changeSettings: ((AppSettings) -> AppSettings) -> Unit = {},
    val setAudience: (AudienceMode) -> Unit = {},
    val setHandRaise: (Boolean) -> Unit = {},
    val setExposure: (Int) -> Unit = {},
    val setAspect: (SceneAspect) -> Unit = {},
    val dismissTip: () -> Unit = {},
    val allowStorage: () -> Unit = {},
    val retryCamera: () -> Unit = {},
    val keepPhoto: () -> Unit = {},
    val retakePhoto: () -> Unit = {},
    val sharePhoto: (Uri) -> Unit = {},
)

internal enum class CameraSheet { MORE, POSES, PHOTOSHOOT }

internal val TopRowHeight = 48.dp
internal val ShutterRowHeight = 96.dp

/** @param gap between the top row, the preview, the pose strip and the shutter row */
internal data class CameraLayout(val preview: DpSize, val showStrip: Boolean, val gap: Dp)

/**
 * The preview gets the full width. Where that doesn't fit (small phones, 9:16) the pose strip makes room, and only then
 * the preview shrinks; the shutter row never does.
 */
internal fun cameraLayout(width: Dp, height: Dp, ratio: Float, stripHeight: Dp): CameraLayout {
    val room = (height - TopRowHeight - ShutterRowHeight).coerceAtLeast(120.dp)
    fun fit(available: Dp): DpSize {
        val w = min(width, available.coerceAtLeast(1.dp) * ratio)
        return DpSize(w, w / ratio)
    }
    val withStrip = fit(room - stripHeight)
    val alone = fit(room)
    val showStrip = withStrip.width >= alone.width * 0.9f
    val preview = if (showStrip) withStrip else alone
    val free = (room - preview.height - if (showStrip) stripHeight else 0.dp).coerceAtLeast(0.dp)
    return CameraLayout(preview, showStrip, free / if (showStrip) 3 else 2)
}

/**
 * The whole camera screen without the camera: [preview] fills the viewfinder.
 *
 * @param flash 0..1, how bright the "photo taken" flash is now; read while drawing
 */
@Composable
internal fun CameraContent(
    state: CameraScreenState,
    frames: CameraFrames,
    actions: CameraActions,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    flash: () -> Float = { 0f },
    preview: @Composable () -> Unit,
) {
    val ui = state.ui
    var sheet by rememberSaveable { mutableStateOf<CameraSheet?>(null) }
    BackHandler(ui.review != null, actions.keepPhoto)
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim)) {
        // Under the photo just taken nothing of the camera is there for a screen reader.
        Box(if (ui.review != null) Modifier.clearAndSetSemantics {} else Modifier) {
            Viewfinder(state, frames, actions, snackbar, flash, onSheet = { sheet = it }, preview)
        }
        AnimatedContent(
            targetState = ui.review,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "review",
        ) { review ->
            if (review != null) {
                PhotoReviewPanel(
                    photo = review.uri,
                    ratio = ui.aspect.ratio,
                    handsFree = state.handsFree,
                    onKeep = actions.keepPhoto,
                    onRetake = actions.retakePhoto,
                    onShare = { actions.sharePhoto(review.uri) },
                )
            }
        }
    }
    when (sheet) {
        CameraSheet.MORE -> MoreSheet(state, actions, onDismiss = { sheet = null })
        CameraSheet.POSES -> PosePickerSheet(
            poses = state.poses,
            favorites = state.favorites,
            current = ui.pose,
            mirrored = state.mirrored,
            onSelect = { actions.selectPose(it); sheet = null },
            onDismiss = { sheet = null },
        )
        CameraSheet.PHOTOSHOOT -> PhotoshootSheet(
            initial = ui.timer as? TimerOption.Photoshoot,
            onSet = { actions.setTimer(it); sheet = null },
            onDismiss = { sheet = null },
        )
        null -> Unit
    }
}

@Composable
private fun Viewfinder(
    state: CameraScreenState,
    frames: CameraFrames,
    actions: CameraActions,
    snackbar: SnackbarHostState,
    flash: () -> Float,
    onSheet: (CameraSheet) -> Unit,
    preview: @Composable () -> Unit,
) {
    val ui = state.ui
    var enlarged by rememberSaveable { mutableStateOf(false) }
    val showLarge = enlarged && ui.pose != null
    // Under the review the sample may still be open; back answers the review first.
    BackHandler(showLarge && ui.review == null) { enlarged = false }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val width = maxWidth
        val layout = cameraLayout(width, maxHeight, ui.aspect.ratio, stripHeight())
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(layout.gap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CameraTopRow(
                flash = ui.flash.takeIf { state.hasFlash },
                timer = ui.timer,
                poseName = if (layout.showStrip) null else ui.pose?.name ?: "Choose a pose",
                onClose = actions.back,
                onFlash = actions.cycleFlash,
                onTimer = actions.setTimer,
                onPhotoshoot = { onSheet(CameraSheet.PHOTOSHOOT) },
                onPoses = { onSheet(CameraSheet.POSES) },
                onMore = { onSheet(CameraSheet.MORE) },
            )
            Box(
                Modifier
                    .size(layout.preview)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                preview()
                if (ui.cameraError == null) {
                    GuideOverlay(state, frames, actions, Modifier.fillMaxSize())
                    PreviewHud(state, actions, previewWidth = layout.preview.width, onEnlarge = { enlarged = true })
                } else {
                    CameraProblem(ui.cameraError, actions.retryCamera)
                }
                Canvas(Modifier.fillMaxSize()) { flash().let { if (it > 0f) drawRect(Color.White, alpha = it.coerceAtMost(1f)) } }
            }
            // The large sample reaches over the strip, which then steps aside instead of showing half its pictures.
            if (layout.showStrip && showLarge) {
                Spacer(Modifier.height(stripHeight()))
            } else if (layout.showStrip) {
                PoseStrip(
                    poses = state.poses,
                    current = ui.pose,
                    mirrored = state.mirrored,
                    currentMirrored = state.sampleMirrored,
                    width = width,
                    onSelect = actions.selectPose,
                    onAll = { onSheet(CameraSheet.POSES) },
                    modifier = Modifier.height(stripHeight()),
                )
            }
            ShutterRow(
                lastPhoto = ui.lastPhoto,
                running = state.session != null,
                timer = ui.timer,
                capturing = ui.capturing,
                enabled = ui.cameraError == null,
                matched = state.matched,
                frames = frames,
                onPhotos = actions.openPhotos,
                onShutter = actions.shutter,
                onFlipLens = actions.flipLens,
            )
        }
        AnimatedVisibility(
            visible = showLarge,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = TopRowHeight + layout.gap, bottom = ShutterRowHeight)
                .widthIn(max = 480.dp)
                .fillMaxWidth(),
            enter = scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec(), 0.3f, SampleCorner) + fadeIn(),
            exit = scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), 0.3f, SampleCorner) + fadeOut(),
        ) {
            ui.pose?.let { LargeSample(it, state.sampleMirrored, onFlip = actions.flipPose, onClose = { enlarged = false }) }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = ShutterRowHeight))
    }
}

/** The large sample grows out of the small one. */
private val SampleCorner = TransformOrigin(0.12f, 0.12f)

/** Name (one line at the user's text size) and pictures. */
@Composable
private fun stripHeight(): Dp = with(LocalDensity.current) { StripNameHeight.toDp() } + StripPicturesHeight

/** Everything that stands on the preview and can be pressed or read; the guide itself is in [GuideOverlay]. */
@Composable
private fun PreviewHud(state: CameraScreenState, actions: CameraActions, previewWidth: Dp, onEnlarge: () -> Unit) {
    val ui = state.ui
    Box(Modifier.fillMaxSize().padding(10.dp)) {
        ui.pose?.takeIf { ui.hasPose }?.let { pose ->
            SmallSample(pose, state.sampleMirrored, width = (previewWidth * 0.27f).coerceIn(72.dp, 96.dp), onClick = onEnlarge)
        }
        Row(
            Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.session?.isPhotoshoot == true) {
                ShotCount(state.session)
            } else {
                if (ui.hasPose && !ui.autoFit) FitToMeButton(actions.fitGuide)
                ZoomChip(ui.zoom, state.zoomRange, actions.setZoom)
            }
        }
        CountdownNumber(state.countdown, Modifier.align(Alignment.Center))
        if (state.showTip && ui.hasPose) {
            TipCard(actions.dismissTip, Modifier.align(Alignment.BottomCenter).fillMaxWidth())
        } else {
            CuePill(cueFor(state), actions.allowStorage, Modifier.align(Alignment.BottomCenter))
        }
    }
}
