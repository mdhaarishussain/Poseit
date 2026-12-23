package com.poseit.app.review

import android.Manifest
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import com.poseit.app.PoseitApp
import com.poseit.app.camera.DeviceTilt
import com.poseit.app.data.AppSettings
import com.poseit.app.data.GuideStyle
import com.poseit.app.data.Strictness
import com.poseit.app.pose.BodyPart
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.coach.CaptureState
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.pose.match.CoachHint
import com.poseit.app.pose.match.FigureMatch
import com.poseit.app.pose.match.HintKind
import com.poseit.app.pose.match.MatchResult
import com.poseit.app.pose.scene.OverlayTransform
import com.poseit.app.ui.camera.AudienceMode
import com.poseit.app.ui.camera.CameraActions
import com.poseit.app.ui.camera.CameraContent
import com.poseit.app.ui.camera.CameraFrames
import com.poseit.app.ui.camera.CameraScreen
import com.poseit.app.ui.camera.CameraScreenState
import com.poseit.app.ui.camera.CameraUiState
import com.poseit.app.ui.camera.CoachingState
import com.poseit.app.ui.camera.CueTone
import com.poseit.app.ui.camera.LiveFrame
import com.poseit.app.ui.camera.PhotoReview
import com.poseit.app.ui.camera.REVIEW_MILLIS
import com.poseit.app.ui.camera.ShutterRowHeight
import com.poseit.app.ui.camera.TimerOption
import com.poseit.app.ui.camera.TopRowHeight
import com.poseit.app.ui.camera.WrongLimb
import com.poseit.app.ui.camera.cameraLayout
import com.poseit.app.ui.camera.cueFor
import com.poseit.app.ui.camera.nextZoom
import com.poseit.app.ui.camera.wrongLimb
import com.poseit.app.ui.camera.zoomLabel
import com.poseit.app.ui.theme.PoseitDarkTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog

/** What the camera screen does when it is touched, and that it survives a phone whose camera and detector fail. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
class CameraScreenTest {

    private val crashes = CrashCollector()
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(crashes).around(compose)

    private val app: PoseitApp get() = ApplicationProvider.getApplicationContext()
    private val poses = BuiltInPoses.all
    private var state by mutableStateOf(
        CameraScreenState(CameraUiState(pose = BuiltInPoses.all[4], poseLoaded = true), poses = BuiltInPoses.all, hasFlash = true, zoomRange = 1f..4f),
    )
    private val transform = mutableStateOf(OverlayTransform.IDENTITY)

    private fun show(actions: CameraActions) = compose.setContent {
        val frames = remember {
            CameraFrames(mutableStateOf(LiveFrame.EMPTY), transform, mutableStateOf<DeviceTilt?>(null), mutableStateOf<Int?>(50), mutableStateOf<CaptureState>(CaptureState.Idle))
        }
        PoseitDarkTheme { CameraContent(state, frames, actions) { Box(Modifier.fillMaxSize()) } }
    }

    private fun ui(change: (CameraUiState) -> CameraUiState) {
        state = state.copy(ui = change(state.ui))
        compose.waitForIdle()
    }

    /** Lets waits inside effects pass too. */
    private fun settle() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
    }

    private fun waitFor(what: String, condition: () -> Boolean) {
        repeat(200) {
            settle()
            if (condition()) return
            Thread.sleep(50)
        }
        throw AssertionError("Not true in time: $what. ${ShadowLog.getLogs().filter { it.type >= Log.WARN }.takeLast(8).map { "${it.tag}: ${it.msg}" }}")
    }

    private fun tap(label: String) = compose.onNode(hasContentDescription(label) and hasClickAction()).performClick()
    private fun tapText(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()

    // ------------------------------------------------------------------ what is said and shown

    @Test
    fun `one thing at a time`() {
        val hint = CoachHint("Raise your right arm", HintKind.POSE, 0.5f, BodyPart.RIGHT_ARM)
        val light = CoachHint("Too dark. Find more light", HintKind.POSE, 0.5f)
        fun cue(hint: CoachHint?, change: CameraScreenState.() -> CameraScreenState = { this }) =
            cueFor(state.copy(coaching = CoachingState(hint, light)).change())

        assertEquals("Raise your right arm", cue(hint)?.text)
        assertEquals("Hold still", cue(hint) { copy(matched = true) }?.text)
        assertEquals(CueTone.STORAGE, cue(hint) { copy(storageBlocked = true) }?.tone)
        assertEquals("lighting only when there is nothing else", light.text, cue(null)?.text)
        assertEquals("without a pose there is nothing to correct", light.text, cue(hint) { copy(ui = ui.copy(pose = null)) }?.text)
        val nobody = CoachHint("Point the camera at the person", HintKind.NO_PERSON, 1f)
        assertEquals("Step into the picture", cue(nobody)?.text)
        assertEquals(nobody.text, cue(nobody) { copy(ui = ui.copy(audienceMode = AudienceMode.PHOTOGRAPHER)) }?.text)
        assertNull(cueFor(state))
    }

    @Test
    fun `only the limb the hint is about is highlighted`() {
        fun match(vararg scores: Pair<BodyPart, Float>) = MatchResult(0.5f, listOf(FigureMatch(0.5f, emptyList(), mapOf(*scores), 1f, detectedIndex = 1)), emptyList(), 2)
        val bad = match(BodyPart.LEFT_LEG to 0.1f, BodyPart.RIGHT_ARM to 0.5f)
        fun hint(kind: HintKind, part: BodyPart?) = CoachHint("", kind, 0.5f, part)
        assertEquals(WrongLimb(1, BodyPart.RIGHT_ARM), wrongLimb(bad, hint(HintKind.POSE, BodyPart.RIGHT_ARM)))
        assertNull(wrongLimb(bad, hint(HintKind.POSE, BodyPart.HEAD)))
        assertNull(wrongLimb(bad, hint(HintKind.FRAMING, null)))
        assertEquals(WrongLimb(1, BodyPart.LEFT_LEG), wrongLimb(bad, null))
        assertNull(wrongLimb(match(BodyPart.LEFT_LEG to 0.6f), null))
        assertNull(wrongLimb(MatchResult.EMPTY, hint(HintKind.POSE, BodyPart.LEFT_ARM)))
    }

    @Test
    fun `the preview shrinks before the shutter does`() {
        val phone = cameraLayout(360.dp, 724.dp, 3f / 4f, 100.dp)
        assertEquals(360.dp, phone.preview.width)
        assertTrue(phone.showStrip)
        val small = cameraLayout(360.dp, 568.dp, 3f / 4f, 100.dp)
        assertFalse(small.showStrip)
        assertTrue(small.preview.width > 300.dp)
        for (height in listOf(400.dp, 568.dp, 640.dp, 724.dp, 900.dp)) for (ratio in listOf(0.5625f, 0.75f, 1f)) {
            val l = cameraLayout(360.dp, height, ratio, 100.dp)
            val used = TopRowHeight + l.preview.height + ShutterRowHeight + (if (l.showStrip) 100.dp else 0.dp)
            assertTrue("$height $ratio uses $used", used <= height + 0.5.dp)
        }
    }

    @Test
    fun `zoom goes round its steps`() {
        assertEquals(2f, nextZoom(1f, 1f..8f), 0f)
        assertEquals(1f, nextZoom(2f, 1f..8f), 0f)
        assertEquals(0.5f, nextZoom(2f, 0.5f..8f), 0f)
        assertEquals(1f, nextZoom(1.4f, 1f..8f), 0f)
        assertEquals("1x", zoomLabel(1f))
        assertEquals("1.4x", zoomLabel(1.4f))
        assertEquals("0.5x", zoomLabel(0.5f))
    }

    // ------------------------------------------------------------------ controls

    @Test
    fun `shutter, lens, photos, flash and close`() {
        val done = mutableListOf<String>()
        show(
            CameraActions(
                back = { done += "back" }, openPhotos = { done += "photos" }, shutter = { done += "shutter" },
                flipLens = { done += "lens" }, cycleFlash = { done += "flash" }, setZoom = { done += "zoom $it" },
            ),
        )
        listOf("Close camera", "Your photos", "Take a photo", "Switch camera", "Flash off", "Zoom 1x").forEach { tap(it) }
        assertEquals(listOf("back", "photos", "shutter", "lens", "flash", "zoom 2.0"), done)
    }

    @Test
    fun `timer menu and photoshoot`() {
        show(CameraActions(setTimer = { t -> ui { it.copy(timer = t) } }))
        tap("Timer off")
        tapText("5 seconds")
        compose.waitForIdle()
        assertEquals(TimerOption.Delay(5), state.ui.timer)
        compose.onNode(hasContentDescription("Start the timer")).assertIsDisplayed()

        tap("Timer 5 seconds")
        tapText("Photoshoot")
        compose.waitForIdle()
        tapText("10")
        tapText("Use photoshoot")
        compose.waitForIdle()
        assertEquals(TimerOption.Photoshoot(10, 3), state.ui.timer)
    }

    @Test
    fun `the sample grows with its steps and shrinks again`() {
        show(CameraActions())
        val pose = state.ui.pose!!
        compose.onAllNodesWithText(pose.tips.first()).assertCountEquals(0)
        tap("Picture of ${pose.name}. Show it large with the steps")
        compose.waitForIdle()
        compose.onNodeWithText(pose.tips.first(), useUnmergedTree = true).assertIsDisplayed()
        tap("Make the picture small again")
        compose.waitForIdle()
        compose.onAllNodesWithText(pose.tips.first(), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `back answers what is on top`() {
        val done = mutableListOf<String>()
        state = state.copy(handsFree = false)
        val leave = object : OnBackPressedCallback(true) { override fun handleOnBackPressed() { done += "leave" } }
        // First, so it comes after everything the screen adds, as the navigation does.
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.addCallback(leave) }
        show(CameraActions(keepPhoto = { done += "keep"; state = state.copy(ui = state.ui.copy(review = null)) }))
        fun back() {
            Espresso.pressBack()
            compose.waitForIdle()
        }

        tap("More")
        compose.waitForIdle()
        back()
        compose.onAllNodesWithText("Take the photo for me").assertCountEquals(0)

        tap("Picture of ${state.ui.pose!!.name}. Show it large with the steps")
        compose.waitForIdle()
        ui { it.copy(review = PhotoReview(Uri.parse("content://photo/1"), 90)) }
        back()
        assertEquals("the photo first, though the sample is still open", listOf("keep"), done)
        compose.onNodeWithContentDescription("Make the picture small again").assertIsDisplayed()
        back()
        compose.onAllNodes(hasContentDescription("Make the picture small again")).assertCountEquals(0)
        assertEquals(listOf("keep"), done)
        back()
        assertEquals(listOf("keep", "leave"), done)
    }

    @Test
    fun `dragging moves the guide and fit to me brings it back`() {
        var fitted = false
        show(CameraActions(moveGuide = { transform.value = it(transform.value); ui { u -> u.copy(autoFit = false) } }, fitGuide = { fitted = true }))
        compose.onNodeWithContentDescription("Camera picture with the outline", substring = true).performTouchInput {
            down(center); repeat(10) { moveBy(Offset(20f, 0f)) }; up()
        }
        compose.waitForIdle()
        assertTrue("moved to ${transform.value}", transform.value.offsetX > 0.1f)
        tapText("Fit to me")
        assertTrue(fitted)
    }

    @Test
    fun `without a guide a drag does nothing`() {
        state = state.copy(settings = AppSettings(guide = GuideStyle.OFF))
        var moved = false
        show(CameraActions(moveGuide = { moved = true }))
        compose.onNodeWithContentDescription("Camera picture.", substring = true).performTouchInput {
            down(center); repeat(10) { moveBy(Offset(20f, 0f)) }; up()
        }
        compose.waitForIdle()
        assertFalse(moved)
    }

    @Test
    fun `strip picks by tap and by swipe`() {
        show(CameraActions(selectPose = { p -> ui { it.copy(pose = p) } }))
        val next = poses[5]
        tap(next.name)
        compose.waitForIdle()
        assertEquals(next.id, state.ui.pose?.id)
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeLeft(startX = centerX, endX = centerX - 200f, durationMillis = 400) }
        settle()
        assertNotEquals("a swipe picks the pose that stops in the middle", next.id, state.ui.pose?.id)
        assertTrue(poses.indexOfFirst { it.id == state.ui.pose?.id } > 5)
    }

    @Test
    fun `picker chooses a pose of another kind, or none`() {
        val picked = mutableListOf<PoseTemplate?>()
        show(CameraActions(selectPose = { picked += it }))
        tap("All poses")
        compose.waitForIdle()
        tapText("Sitting")
        compose.waitForIdle()
        val pose = BuiltInPoses.byId("sit_crossed_legs")!!
        tapText(pose.name)
        compose.waitForIdle()
        tap("All poses")
        compose.waitForIdle()
        tapText("No pose")
        compose.waitForIdle()
        assertEquals(listOf(pose.id, null), picked.map { it?.id })
    }

    @Test
    fun `more changes the settings`() {
        show(CameraActions(changeSettings = { state = state.copy(settings = it(state.settings)) }, flipPose = { ui { it.copy(poseMirrored = !it.poseMirrored) } }))
        tap("More")
        compose.waitForIdle()
        listOf("Take the photo for me", "Strict", "Spoken help", "Picture", "Flip the pose").forEach {
            compose.onAllNodes(hasText(it) and hasClickAction())[0].performScrollTo().performClick()
            compose.waitForIdle()
        }
        val s = state.settings
        assertFalse(s.autoCapture)
        assertEquals(Strictness.STRICT, s.strictness)
        assertFalse(s.voiceGuidance)
        assertEquals(GuideStyle.PICTURE, s.guide)
        assertTrue(state.ui.poseMirrored)
    }

    @Test
    fun `tip, camera problem and storage notice`() {
        val done = mutableListOf<String>()
        state = state.copy(showTip = true)
        show(CameraActions(dismissTip = { done += "tip" }, retryCamera = { done += "retry" }, allowStorage = { done += "storage" }))
        tapText("Got it")
        state = state.copy(showTip = false, storageBlocked = true)
        compose.waitForIdle()
        tapText("Allow")
        ui { it.copy(cameraError = "The camera is being used by another app") }
        compose.onNode(hasContentDescription("Take a photo")).assertIsNotEnabled()
        tapText("Try again")
        assertEquals(listOf("tip", "storage", "retry"), done)
    }

    // ------------------------------------------------------------------ after the shot

    private fun showReview(handsFree: Boolean, done: MutableList<String>) {
        compose.mainClock.autoAdvance = false
        state = state.copy(handsFree = handsFree, ui = state.ui.copy(review = PhotoReview(Uri.parse("content://photo/1"), 90)))
        show(CameraActions(keepPhoto = { done += "keep"; state = state.copy(ui = state.ui.copy(review = null)) }, retakePhoto = { done += "retake" }, sharePhoto = { done += "share" }))
        compose.mainClock.advanceTimeBy(500)
    }

    @Test
    fun `an untouched photo is kept after a while`() {
        val done = mutableListOf<String>()
        showReview(handsFree = true, done)
        compose.mainClock.advanceTimeBy(REVIEW_MILLIS - 1000L)
        assertEquals(emptyList<String>(), done)
        compose.mainClock.advanceTimeBy(1500)
        assertEquals(listOf("keep"), done)
    }

    @Test
    fun `a touch stops the clock`() {
        val done = mutableListOf<String>()
        showReview(handsFree = true, done)
        compose.onNodeWithContentDescription("The photo you just took").performTouchInput { down(center); up() }
        compose.mainClock.advanceTimeBy(REVIEW_MILLIS * 3L)
        assertEquals(emptyList<String>(), done)
        tap("Share")
        tapText("Retake")
        assertEquals(listOf("share", "retake"), done)
    }

    @Test
    fun `a photo taken by hand waits`() {
        val done = mutableListOf<String>()
        showReview(handsFree = false, done)
        compose.mainClock.advanceTimeBy(REVIEW_MILLIS * 3L)
        assertEquals(emptyList<String>(), done)
        tapText("Keep")
        assertEquals(listOf("keep"), done)
    }

    // ------------------------------------------------------------------ the real screen, on a phone without a camera

    private fun showScreen(onBack: () -> Unit = {}) = compose.setContent { CameraScreen("stand_hand_on_hip", initialMirrored = true, onBack = onBack, onOpenGallery = {}) }

    private fun waitForText(text: String) = compose.waitUntil(15_000) { compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `works without a camera or a detector`() {
        runBlocking { app.container.settingsRepository.update { AppSettings(onboardingDone = true) } }
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        showScreen()
        waitForText("Try again")
        tapText("Try again")
        tap("Switch camera")
        compose.waitForIdle()
        tap("More")
        compose.waitForIdle()
        compose.onNode(hasText("Spoken help") and hasClickAction()).performScrollTo().performClick()
        waitFor("the setting is saved") { !runBlocking { app.container.settingsRepository.settings.first() }.voiceGuidance }
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        crashes.assertNoCrashes()
    }

    @Test
    fun `asks for the camera, explains it and leads to the settings`() {
        var left = false
        showScreen(onBack = { left = true })
        waitForText("Allow camera")
        assertEquals(Manifest.permission.CAMERA, shadowOf(compose.activity).lastRequestedPermission.requestedPermissions.single())
        tap("Close camera")
        assertTrue(left)

        // Denied once, and Android won't show its dialog again: only the settings help now.
        app.getSharedPreferences("poseit_camera_permissions", 0).edit().putBoolean(Manifest.permission.CAMERA, true).commit()
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitForText("Open settings")
        tapText("Open settings")
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, shadowOf(compose.activity).nextStartedActivity.action)

        // Allowed in the settings: the camera is there on return.
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitUntil(15_000) { compose.onAllNodes(hasContentDescription("Switch camera")).fetchSemanticsNodes().isNotEmpty() }
        crashes.assertNoCrashes()
    }
}
