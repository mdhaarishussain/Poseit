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
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.delay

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
    /** The card that explains the camera the first time; not over a camera that doesn't work. */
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
    /** True while somebody reads at the phone: no words to the person posing and no photo by itself. */
    val setPaused: (Boolean) -> Unit = {},
    val keepPhoto: () -> Unit = {},
    val retakePhoto: () -> Unit = {},
    val sharePhoto: (Uri) -> Unit = {},
)

internal enum class CameraSheet { MORE, POSES, PHOTOSHOOT }

internal val TopRowHeight = 48.dp
internal val ShutterRowHeight = 96.dp

/**
 * @param band height of what stands below the preview: the poses, or the words to whoever is posing. 0 for nothing.
 * @param stripHasName the name of the pose stands over the strip; without room for it, it is in the top row
 * @param gap between the top row, the preview, the band and the shutter row
 */
internal data class CameraLayout(val preview: DpSize, val band: Dp, val stripHasName: Boolean, val gap: Dp)

/**
 * The preview gets the full width. Where that doesn't fit (small phones, 9:16) the name leaves the strip, and only then
 * the preview shrinks; the shutter row never does. With a pose there is always a band, so that the words to the person
 * have a place where they don't cover their legs.
 */
internal fun cameraLayout(width: Dp, height: Dp, ratio: Float, nameHeight: Dp, withPose: Boolean): CameraLayout {
    val room = (height - TopRowHeight - ShutterRowHeight).coerceAtLeast(StripPicturesHeight + 40.dp)
    fun fit(available: Dp): DpSize {
        val w = min(width, available * ratio)
        return DpSize(w, w / ratio)
    }
    val fullBand = nameHeight + StripPicturesHeight
    val stripHasName = fit((room - fullBand).coerceAtLeast(1.dp)).width >= fit(room).width * 0.9f
    val band = if (stripHasName) fullBand else if (withPose) StripPicturesHeight + 8.dp else 0.dp
    val preview = fit(room - band)
    val free = (room - preview.height - band).coerceAtLeast(0.dp)
    return CameraLayout(preview, band, stripHasName, free / if (band > 0.dp) 3 else 2)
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
    // Back waits for the photo that is being saved, but not for ever: a camera that hangs must let people go.
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(ui.capturing) {
        waited = false
        delay(BACK_WAITS_MS)
        waited = true
    }
    BackHandler(ui.capturing && !waited) {}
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
                    pose = ui.pose.takeIf { ui.hasPose },
                    // The same side as the photo, which is a mirror image only if the user wants it to be.
                    poseMirrored = ui.poseMirrored != (state.mirrored && state.settings.mirrorFrontPhotos),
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

/** What stands between the preview and the shutter. */
private enum class Band { POSES, WORDS, NOTHING }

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
    val reading = showLarge || state.showTip
    // Under the review the sample may still be open; back answers the review first.
    BackHandler(showLarge && ui.review == null) { enlarged = false }
    LaunchedEffect(reading) { actions.setPaused(reading) }

    val cue = cueFor(state).takeIf { !reading && ui.cameraError == null }
    val coached = isCoached(cue)
    var posesWanted by remember { mutableStateOf(false) }
    LaunchedEffect(posesWanted, ui.pose?.id) {
        if (posesWanted) delay(POSES_MILLIS)
        posesWanted = false
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val width = maxWidth
        val nameHeight = with(LocalDensity.current) { StripNameHeight.toDp() }
        // Until the first pose is there it counts as one: the preview must not change its size under the camera.
        val layout = cameraLayout(width, maxHeight, ui.aspect.ratio, nameHeight, withPose = ui.hasPose || !ui.poseLoaded)
        val band = when {
            reading -> Band.NOTHING
            coached && !posesWanted && layout.band > 0.dp -> Band.WORDS
            else -> Band.POSES
        }
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(layout.gap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CameraTopRow(
                flash = ui.flash.takeIf { state.hasFlash },
                timer = ui.timer,
                poseName = ui.pose?.name ?: "Choose a pose",
                showPoseName = !layout.stripHasName || band == Band.WORDS,
                capturing = ui.capturing,
                onClose = actions.back,
                onFlash = actions.cycleFlash,
                onTimer = actions.setTimer,
                onPhotoshoot = { onSheet(CameraSheet.PHOTOSHOOT) },
                onPoses = { if (band == Band.WORDS) posesWanted = true else onSheet(CameraSheet.POSES) },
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
                    PreviewHud(state, cue.takeIf { !coached }, actions, previewWidth = layout.preview.width, onEnlarge = { enlarged = true })
                } else {
                    CameraProblem(ui.cameraError, actions.retryCamera)
                }
                Canvas(Modifier.fillMaxSize()) { flash().let { if (it > 0f) drawRect(Color.White, alpha = it.coerceAtMost(1f)) } }
            }
            if (layout.band > 0.dp) {
                AnimatedContent(
                    targetState = band,
                    modifier = Modifier.fillMaxWidth().height(layout.band),
                    transitionSpec = { fadeIn() togetherWith fadeOut() using null },
                    label = "band",
                ) { shown ->
                    when (shown) {
                        Band.POSES -> PoseStrip(
                            poses = state.poses,
                            current = ui.pose,
                            showName = layout.stripHasName,
                            mirrored = state.mirrored,
                            currentMirrored = state.sampleMirrored,
                            width = width,
                            onSelect = actions.selectPose,
                            onAll = { onSheet(CameraSheet.POSES) },
                            modifier = Modifier.fillMaxSize(),
                        )
                        Band.WORDS -> Box(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                            CuePill(cue.takeIf { coached }, actions)
                        }
                        // The card being read lies over it.
                        Band.NOTHING -> Spacer(Modifier.fillMaxSize())
                    }
                }
            }
            if (!state.showTip) {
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
        // In place of the strip and the shutter, so the outline it speaks of stays in view.
        if (state.showTip) TipCard(actions.dismissTip, Modifier.align(Alignment.BottomCenter).padding(12.dp).widthIn(max = 480.dp).fillMaxWidth())
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = ShutterRowHeight))
    }
}

/** The large sample grows out of the small one. */
private val SampleCorner = TransformOrigin(0.12f, 0.12f)

/** How long the poses stay after a tap on the name of the pose, from the last one picked. */
internal const val POSES_MILLIS = 8000L

/** How long Back waits for a photo that is being saved; it is saved without the screen too. */
private const val BACK_WAITS_MS = 3000L

/** How long the words keep their place while there is nothing to say. */
internal const val QUIET_MILLIS = 3000L

/**
 * Whether somebody is in view and being told what to do. It starts with the first word and ends when nobody is in view
 * or nothing was said for [QUIET_MILLIS], so the poses don't come and go between two corrections.
 */
@Composable
private fun isCoached(cue: Cue?): Boolean {
    val toSomebody = cue?.tone == CueTone.CORRECTION || cue?.tone == CueTone.MATCHED
    val nobody = cue?.tone == CueTone.NOBODY
    var coached by remember { mutableStateOf(false) }
    LaunchedEffect(toSomebody, nobody) {
        if (!toSomebody && !nobody) delay(QUIET_MILLIS)
        coached = toSomebody
    }
    return toSomebody || (coached && !nobody)
}

/**
 * Everything that stands on the preview and can be pressed or read; the guide itself is in [GuideOverlay].
 *
 * @param cue only what is not said to somebody in view, who would have it over their feet
 */
@Composable
private fun PreviewHud(state: CameraScreenState, cue: Cue?, actions: CameraActions, previewWidth: Dp, onEnlarge: () -> Unit) {
    val ui = state.ui
    Box(Modifier.fillMaxSize().padding(10.dp)) {
        ui.pose?.takeIf { ui.hasPose }?.let { pose ->
            SmallSample(pose, state.sampleMirrored, width = (previewWidth * 0.27f).coerceIn(72.dp, 96.dp), onClick = onEnlarge)
        }
        Column(Modifier.align(Alignment.TopEnd), horizontalAlignment = Alignment.End) {
            if (state.session?.isPhotoshoot == true) {
                ShotCount(state.session)
            } else if (state.countdown == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (ui.hasPose && !ui.autoFit) FitToMeButton(actions.fitGuide)
                    ZoomChip(ui.zoom, state.zoomRange, actions.setZoom)
                }
            }
            // The corner opposite the sample: in the middle it would cover the face it counts for.
            CountdownNumber(state.countdown)
        }
        CuePill(cue, actions, Modifier.align(Alignment.BottomCenter))
    }
}
