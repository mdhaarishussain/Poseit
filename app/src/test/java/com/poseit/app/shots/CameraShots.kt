package com.poseit.app.shots

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.poseit.app.camera.DeviceTilt
import com.poseit.app.camera.FlashMode
import com.poseit.app.camera.SceneAspect
import com.poseit.app.data.AppSettings
import com.poseit.app.data.GridType
import com.poseit.app.data.GuideStyle
import com.poseit.app.detect.GuideRenderer
import com.poseit.app.pose.BodyPart
import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.Vec2
import com.poseit.app.pose.coach.CaptureState
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.pose.match.CoachHint
import com.poseit.app.pose.match.FigureMatch
import com.poseit.app.pose.match.HintKind
import com.poseit.app.pose.match.MatchResult
import com.poseit.app.pose.scene.OverlayTransform
import com.poseit.app.ui.camera.CameraActions
import com.poseit.app.ui.camera.CameraContent
import com.poseit.app.ui.camera.CameraFrames
import com.poseit.app.ui.camera.CameraPermissionScreen
import com.poseit.app.ui.camera.CameraScreenState
import com.poseit.app.ui.camera.CameraUiState
import com.poseit.app.ui.camera.CoachingState
import com.poseit.app.ui.camera.LiveFrame
import com.poseit.app.ui.camera.MoreOptions
import com.poseit.app.ui.camera.PhotoReview
import com.poseit.app.ui.camera.PhotoshootOptions
import com.poseit.app.ui.camera.PosePicker
import com.poseit.app.ui.camera.SessionInfo
import com.poseit.app.ui.camera.TimerOption
import com.poseit.app.ui.theme.PoseitDarkTheme
import org.junit.Test
import org.robolectric.annotation.Config

/** The camera with a photo of a person where the live picture would be. Bars of a phone with three buttons included. */
class CameraShots : Shots() {

    @Test fun matching() = camera("matching", hint = hint("Step back", HintKind.FRAMING), score = 45)

    @Test fun correction() = camera("correction", pose = "stand_hand_in_hair", hint = hint("Raise your left hand", part = BodyPart.LEFT_ARM), score = 62)

    @Test fun longCorrection() = camera(
        "correction_long", pose = "stand_hand_in_hair", score = 62, guide = GuideStyle.PICTURE,
        hint = hint("Bring your right hand closer to your body", part = BodyPart.RIGHT_ARM),
    )

    @Test fun leg() = camera(
        "leg", pose = "stand_crossed_ankles", score = 58, hint = hint("Right foot in front of your left", part = BodyPart.RIGHT_LEG),
    )

    @Test fun mirroredCorrection() = camera(
        "front_correction", pose = "stand_hand_in_hair", mirrored = true, score = 62, hint = hint("Left hand behind your head", part = BodyPart.LEFT_ARM),
    )

    @Test fun matched() = camera("matched", score = 100, matched = true, capture = CaptureState.Countdown(2, 0.45f, manual = false), countdown = 2)

    @Test fun bright() = camera(
        "bright", photo = "sit_crossed_legs", pose = "sit_crossed_legs", score = 71, wash = true,
        hint = hint("Lower your left arm", part = null), tilt = DeviceTilt(4f, 0f),
    ) { it.copy(ui = it.ui.copy(autoFit = false)) }

    @Test fun nobody() = camera("nobody", photo = null, hint = hint("Step into the frame", HintKind.NO_PERSON), score = null)

    @Test fun lighting() = camera("lighting", score = 88, lighting = "Too dark. Find more light or turn on the flash")

    @Test fun firstTime() = camera("tip", score = 30) { it.copy(showTip = true) }

    @Test fun frontLens() = camera(
        "front", photo = "selfie_peace", pose = "selfie_peace", mirrored = true, score = 86,
        hint = hint("Raise your left hand", part = null),
    )

    @Test fun drawnPose() = camera("drawn", own = true, score = 55, hint = hint("Bend your left elbow more", part = BodyPart.LEFT_ARM))

    @Test fun photoshoot() = camera(
        "photoshoot", score = 74, capture = CaptureState.Countdown(3, 0.2f, manual = true, shot = 2, totalShots = 5), countdown = 3,
        hint = hint("Lift your chin", part = null),
    ) { it.copy(session = SessionInfo(2, 5), ui = it.ui.copy(timer = TimerOption.Photoshoot(5, 3), flash = FlashMode.AUTO)) }

    @Test fun plain() = camera("plain", score = null) {
        it.copy(ui = it.ui.copy(pose = null, timer = TimerOption.Delay(10)))
    }

    @Test fun square() = camera("square", photo = "stand_hand_on_hip", score = 40, hint = hint("Step back", HintKind.FRAMING)) {
        it.copy(ui = it.ui.copy(aspect = SceneAspect.RATIO_1_1))
    }

    @Test fun tall() = camera("tall", pose = "stand_hand_in_hair", score = 40, hint = hint("Left hand behind your head", part = BodyPart.LEFT_ARM)) {
        it.copy(ui = it.ui.copy(aspect = SceneAspect.RATIO_9_16))
    }

    @Test fun enlarged() = camera("sample", score = 62, before = { openSample() })

    @Test @Config(qualifiers = SMALL) fun enlargedSmall() = camera("sample_small", score = 62, before = { openSample() })

    @Test fun error() = camera("error", score = null) { it.copy(ui = it.ui.copy(cameraError = "The camera is being used by another app")) }

    @Test fun noTracking() = camera("no_tracking", score = null) { it.copy(ui = it.ui.copy(detectorError = "x")) }

    @Test @Config(qualifiers = SMALL)
    fun small() = camera("small", pose = "stand_hand_in_hair", hint = hint("Raise your left hand", part = BodyPart.LEFT_ARM), score = 62)

    @Test @Config(qualifiers = SMALL) fun smallPoses() = camera("small_poses", photo = null, hint = hint("Step into the frame", HintKind.NO_PERSON), score = null)

    @Test @Config(qualifiers = SMALL)
    fun smallMatched() = camera("small_matched", score = 100, matched = true, capture = CaptureState.Countdown(2, 0.45f, manual = false), countdown = 2)

    @Test @Config(qualifiers = SMALL) fun smallTip() = camera("tip_small", score = 30) { it.copy(showTip = true) }

    @Test fun largeText() = camera(
        "large_text", pose = "stand_hand_in_hair", hint = hint("Bring your right hand closer to your body", part = BodyPart.RIGHT_ARM),
        score = 62, fontScale = 1.3f,
    )

    @Test fun largeTextTip() = camera("tip_large_text", score = 30, fontScale = 1.3f) { it.copy(showTip = true) }

    @Test fun review() = review("review")

    @Test @Config(qualifiers = SMALL) fun reviewSmall() = review("review_small")

    private fun review(name: String) {
        compose.mainClock.autoAdvance = false
        show(1f) { Screen("stand_hand_on_hip", screen("stand_hand_on_hip").let { it.copy(ui = it.ui.copy(review = PhotoReview(photoUri("stand_hand_on_hip"), 90))) }, frames(null)) }
        compose.mainClock.advanceTimeBy(1600)
        captureCamera(name)
    }

    @Test fun permission() = page("permission") { CameraPermissionScreen(BuiltInPoses.all.first(), false, {}, {}, {}) }

    @Test @Config(qualifiers = SMALL)
    fun permissionDenied() = page("permission_denied", 1.3f) { CameraPermissionScreen(BuiltInPoses.all.first(), true, {}, {}, {}) }

    // Menus and sheets are windows of their own: the whole screen is pictured.
    @OptIn(ExperimentalRoborazziApi::class)
    @Test fun windows() {
        show(1f) { Screen("stand_hand_on_hip", screen("stand_hand_on_hip"), frames("stand_hand_on_hip")) }
        listOf("Timer off" to "timer_menu", "More" to "more_sheet", "All poses" to "picker_sheet").forEach { (button, name) ->
            compose.onNodeWithContentDescription(button).performClick()
            compose.waitForIdle()
            captureScreenRoboImage("build/screenshots/camera_$name.png")
            Espresso.pressBack()
            compose.waitForIdle()
        }
    }

    // The sheets' contents in full.
    @Test fun more() = sheet("more") { MoreOptions(screen("stand_hand_on_hip"), CameraActions()) }

    @Test fun moreLargeText() = sheet("more_large_text", 1.3f) { MoreOptions(screen("stand_hand_on_hip"), CameraActions()) }

    @Test fun picker() = sheet("picker") { PosePicker(BuiltInPoses.all, setOf("fun_twirl"), BuiltInPoses.byId("stand_hand_on_hip"), false) {} }

    @Test fun photoshootSheet() = sheet("photoshoot_sheet") { PhotoshootOptions(null) {} }

    // ------------------------------------------------------------------ helpers

    private fun openSample() = compose.onNodeWithContentDescription("Show it large", substring = true).performClick().let {}

    private fun hint(text: String, kind: HintKind = HintKind.POSE, part: BodyPart? = null) = CoachHint(text, kind, 0.5f, part, figureIndex = 0)

    private fun camera(
        name: String,
        photo: String? = "stand_hand_on_hip",
        pose: String = "stand_hand_on_hip",
        hint: CoachHint? = null,
        lighting: String? = null,
        score: Int? = 60,
        matched: Boolean = false,
        capture: CaptureState = CaptureState.Idle,
        countdown: Int? = null,
        guide: GuideStyle = GuideStyle.OUTLINE,
        mirrored: Boolean = false,
        own: Boolean = false,
        wash: Boolean = false,
        tilt: DeviceTilt? = null,
        fontScale: Float = 1f,
        before: () -> Unit = {},
        change: (CameraScreenState) -> CameraScreenState = { it },
    ) {
        val state = screen(pose, guide, own).copy(
            coaching = CoachingState(hint, lighting?.let { hint(it) }),
            matched = matched,
            countdown = countdown,
            mirrored = mirrored,
        )
        show(fontScale) { Screen(photo, change(state), frames(photo, score, capture, tilt, change(state).ui.aspect), wash) }
        compose.waitForIdle()
        before()
        compose.waitForIdle()
        captureCamera(name)
    }

    private fun screen(pose: String, guide: GuideStyle = GuideStyle.OUTLINE, own: Boolean = false): CameraScreenState {
        val template = BuiltInPoses.byId(pose)!!.let { if (own) it.copy(id = "mine", name = "My own pose", source = PoseSource.DRAWN) else it }
        return CameraScreenState(
            ui = CameraUiState(
                pose = template,
                poseLoaded = true,
                guideOutline = if (own) null else outline(template),
                guidePicture = if (own) null else cutout(template).asImageBitmap(),
                detectorReady = true,
                lastPhoto = photoUri("walk_across"),
            ),
            settings = AppSettings(guide = guide, grid = GridType.THIRDS),
            poses = if (own) listOf(template) + BuiltInPoses.all else BuiltInPoses.all,
            hasFlash = true,
            zoomRange = 1f..8f,
            exposureRange = -12..12,
        )
    }

    private fun frames(
        photo: String?,
        score: Int? = null,
        capture: CaptureState = CaptureState.Idle,
        tilt: DeviceTilt? = null,
        aspect: SceneAspect = SceneAspect.RATIO_3_4,
    ): CameraFrames {
        val person = listOfNotNull(HAND_ON_HIP.takeIf { photo == "stand_hand_on_hip" })
        val match = MatchResult(0.6f, person.map { FigureMatch(0.6f, emptyList(), emptyMap(), 1f, detectedIndex = 0) }, emptyList(), person.size)
        return CameraFrames(
            live = mutableStateOf(LiveFrame(person, person, match, aspect)),
            transform = mutableStateOf(if (photo == "stand_hand_on_hip") OverlayTransform(offsetX = -0.03f, offsetY = -0.01f, scale = 0.98f) else OverlayTransform.IDENTITY),
            tilt = mutableStateOf(tilt),
            score = mutableStateOf(score),
            capture = mutableStateOf(capture),
        )
    }

    @Composable
    private fun Screen(photo: String?, state: CameraScreenState, frames: CameraFrames, wash: Boolean = false) = PoseitDarkTheme {
        Box(Modifier.background(Color.Black).padding(top = 28.dp, bottom = 48.dp)) {
            CameraContent(state, frames, CameraActions()) {
                Image(
                    asset("pose_photos/${photo ?: "stand_hand_on_hip"}.webp").asImageBitmap(),
                    null,
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = (if (state.mirrored) -1f else 1f) * (if (photo == null) 5f else 1f)
                        scaleY = if (photo == null) 5f else 1f
                        if (photo == null) translationX = -size.width * 1.6f
                    },
                    contentScale = ContentScale.Crop,
                )
                if (wash) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.6f)))
            }
        }
    }

    private fun show(fontScale: Float, content: @Composable () -> Unit) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) { content() }
    }

    private fun page(name: String, fontScale: Float = 1f, content: @Composable () -> Unit) {
        show(fontScale) { PoseitDarkTheme { Box(Modifier.background(Color.Black).padding(top = 28.dp, bottom = 48.dp)) { content() } } }
        compose.waitForIdle()
        captureCamera(name)
    }

    private fun sheet(name: String, fontScale: Float = 1f, content: @Composable ColumnScope.() -> Unit) {
        show(fontScale) {
            PoseitDarkTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.width(360.dp).padding(top = 24.dp), content = content)
                }
            }
        }
        compose.waitForIdle()
        captureCamera(name)
    }

    private fun captureCamera(name: String) = compose.onRoot().captureRoboImage("build/screenshots/camera_$name.png")

    private fun asset(path: String): Bitmap = app.assets.open(path).use { BitmapFactory.decodeStream(it) }

    private fun photoUri(id: String): Uri = Uri.parse("file:///android_asset/pose_photos/$id.webp")

    private fun cutout(pose: PoseTemplate) = asset("pose_samples/cut/${pose.id}.webp")

    /** The outline the camera makes from the cut-out. */
    private fun outline(pose: PoseTemplate): ImageBitmap {
        val cut = cutout(pose)
        val pixels = IntArray(cut.width * cut.height).also { cut.getPixels(it, 0, cut.width, 0, 0, cut.width, cut.height) }
        val line = GuideRenderer.render(BooleanArray(pixels.size) { pixels[it] ushr 24 > 127 }, cut.width, cut.height)!!
        return Bitmap.createBitmap(line, cut.width, cut.height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private companion object {
        /** Where the joints are in the photo stand_hand_on_hip. */
        val HAND_ON_HIP = Skeleton(
            mapOf(
                Joint.NOSE to Vec2(0.444f, 0.146f),
                Joint.LEFT_SHOULDER to Vec2(0.546f, 0.230f), Joint.RIGHT_SHOULDER to Vec2(0.325f, 0.247f),
                Joint.LEFT_ELBOW to Vec2(0.690f, 0.300f), Joint.RIGHT_ELBOW to Vec2(0.283f, 0.374f),
                Joint.LEFT_WRIST to Vec2(0.532f, 0.364f), Joint.RIGHT_WRIST to Vec2(0.282f, 0.487f),
                Joint.LEFT_HIP to Vec2(0.475f, 0.476f), Joint.RIGHT_HIP to Vec2(0.353f, 0.482f),
                Joint.LEFT_KNEE to Vec2(0.580f, 0.682f), Joint.RIGHT_KNEE to Vec2(0.369f, 0.677f),
                Joint.LEFT_ANKLE to Vec2(0.694f, 0.867f), Joint.RIGHT_ANKLE to Vec2(0.400f, 0.863f),
            ),
        )
    }
}
