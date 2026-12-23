package com.poseit.app.review

import android.Manifest
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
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
import com.poseit.app.camera.SceneAspect
import com.poseit.app.data.AppSettings
import com.poseit.app.data.GuideStyle
import com.poseit.app.data.Strictness
import com.poseit.app.pose.BodyPart
import com.poseit.app.pose.Joint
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
import com.poseit.app.ui.camera.AudienceMode
import com.poseit.app.ui.camera.CameraActions
import com.poseit.app.ui.camera.CameraContent
import com.poseit.app.ui.camera.CameraFrames
import com.poseit.app.ui.camera.CameraScreen
import com.poseit.app.ui.camera.CameraScreenState
import com.poseit.app.ui.camera.CameraUiState
import com.poseit.app.ui.camera.CoachingState
import com.poseit.app.ui.camera.CueTone
import com.poseit.app.ui.camera.LimbMove
import com.poseit.app.ui.camera.LiveFrame
import com.poseit.app.ui.camera.POSES_MILLIS
import com.poseit.app.ui.camera.PhotoReview
import com.poseit.app.ui.camera.QUIET_MILLIS
import com.poseit.app.ui.camera.REVIEW_SECONDS
import com.poseit.app.ui.camera.ShutterRowHeight
import com.poseit.app.ui.camera.TimerOption
import com.poseit.app.ui.camera.TopRowHeight
import com.poseit.app.ui.camera.WrongLimb
import com.poseit.app.ui.camera.cameraLayout
import com.poseit.app.ui.camera.cueFor
import com.poseit.app.ui.camera.limbMove
import com.poseit.app.ui.camera.nextZoom
import com.poseit.app.ui.camera.rememberTakenByHand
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
        assertEquals("nobody whose feet it could cover", CueTone.NOBODY, cue(nobody)?.tone)
        assertEquals(nobody.text, cue(nobody) { copy(ui = ui.copy(audienceMode = AudienceMode.PHOTOGRAPHER)) }?.text)
        assertNull(cueFor(state))
        assertEquals(CueTone.TIMER, cue(null) { copy(ui = ui.copy(detectorError = "x")) }?.tone)
        assertEquals("the timer is set", light.text, cue(null) { copy(ui = ui.copy(detectorError = "x", timer = TimerOption.Delay(5))) }?.text)
    }

    @Test
    fun `only the limb the hint is about is highlighted`() {
        fun match(vararg scores: Pair<BodyPart, Float>) = MatchResult(0.5f, listOf(FigureMatch(0.5f, emptyList(), mapOf(*scores), 1f, detectedIndex = 1)), emptyList(), 2)
        val bad = match(BodyPart.LEFT_LEG to 0.1f, BodyPart.RIGHT_ARM to 0.5f)
        fun hint(kind: HintKind, part: BodyPart?) = CoachHint("", kind, 0.5f, part)
        assertEquals(WrongLimb(0, 1, BodyPart.RIGHT_ARM), wrongLimb(bad, hint(HintKind.POSE, BodyPart.RIGHT_ARM)))
        assertNull(wrongLimb(bad, hint(HintKind.POSE, BodyPart.HEAD)))
        assertNull(wrongLimb(bad, hint(HintKind.FRAMING, null)))
        assertNull("without words to it", wrongLimb(bad, null))
        assertNull(wrongLimb(MatchResult.EMPTY, hint(HintKind.POSE, BodyPart.LEFT_ARM)))
    }

    @Test
    fun `the arrow goes from the hand to its place on the guide`() {
        val figure = Skeleton(mapOf(Joint.LEFT_ELBOW to Vec2(0.7f, 0.4f), Joint.LEFT_WRIST to Vec2(0.6f, 0.2f)))
        fun move(elbow: Vec2, wrist: Vec2?, transform: OverlayTransform = OverlayTransform.IDENTITY) = limbMove(
            Skeleton(listOfNotNull(Joint.LEFT_ELBOW to elbow, wrist?.let { Joint.LEFT_WRIST to it }).toMap()),
            figure, BodyPart.LEFT_ARM, 0.75f, 0.75f, transform,
        )
        val elbow = Vec2(0.7f, 0.4f)
        val low = Vec2(0.75f, 0.6f)
        fun assertMove(from: Vec2, to: Vec2, move: LimbMove?) {
            assertEquals(from, move?.from)
            assertEquals(to.x, move!!.to.x, 1e-4f)
            assertEquals(to.y, move.to.y, 1e-4f)
        }
        assertMove(low, Vec2(0.6f, 0.2f), move(elbow, low))
        // Where the guide is now.
        assertMove(low, Vec2(0.6f, 0.3f), move(elbow, low, OverlayTransform(offsetY = 0.1f)))
        // The hand is right, the elbow isn't.
        assertMove(low, elbow, move(low, Vec2(0.61f, 0.21f)))
        assertNull("close enough", move(elbow, Vec2(0.61f, 0.21f)))
        assertNull("a hand nobody sees", move(elbow, null))
        assertNull("outside the picture", move(elbow, low, OverlayTransform(offsetY = -0.5f)))
    }

    @Test
    fun `the preview shrinks before the shutter does`() {
        val phone = cameraLayout(360.dp, 724.dp, 3f / 4f, 24.dp, withPose = true)
        assertEquals(360.dp, phone.preview.width)
        assertTrue(phone.stripHasName)
        val small = cameraLayout(360.dp, 568.dp, 3f / 4f, 24.dp, withPose = true)
        assertFalse(small.stripHasName)
        assertTrue("the words to the person need a place", small.band >= 60.dp)
        assertTrue(small.preview.width > 250.dp)
        assertTrue("without a pose nobody is told anything", cameraLayout(360.dp, 568.dp, 3f / 4f, 24.dp, withPose = false).preview.width > 300.dp)
        for (height in listOf(400.dp, 568.dp, 640.dp, 724.dp, 900.dp)) for (ratio in listOf(0.5625f, 0.75f, 1f)) for (pose in listOf(true, false)) {
            val l = cameraLayout(360.dp, height, ratio, 24.dp, pose)
            val used = TopRowHeight + l.preview.height + ShutterRowHeight + l.band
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

    // ------------------------------------------------------------------ words and poses share a place

    private fun say(hint: CoachHint?) {
        state = state.copy(coaching = CoachingState(hint))
        compose.waitForIdle()
    }

    private fun assertStrip(there: Boolean) = compose.onAllNodes(hasContentDescription("All poses")).assertCountEquals(if (there) 1 else 0)

    @Test
    fun `words to somebody in view stand below the picture, not on their feet`() {
        show(CameraActions())
        assertStrip(true)
        val preview = compose.onNodeWithContentDescription("Camera picture with the outline", substring = true)
        val before = preview.getBoundsInRoot()
        val shutter = compose.onNode(hasContentDescription("Take a photo")).getBoundsInRoot()

        say(CoachHint("Raise your left hand", HintKind.POSE, 0.5f, BodyPart.LEFT_ARM))
        assertStrip(false)
        val words = compose.onNodeWithText("Raise your left hand").getBoundsInRoot()
        assertTrue("$words over $before", words.top >= before.bottom)
        assertEquals("nothing else moves", before, preview.getBoundsInRoot())
        assertEquals(shutter, compose.onNode(hasContentDescription("Take a photo")).getBoundsInRoot())

        // Between two corrections the poses don't flash up; after a while without any they are back.
        say(null)
        assertStrip(false)
        compose.mainClock.advanceTimeBy(QUIET_MILLIS + 500)
        compose.waitForIdle()
        assertStrip(true)

        say(CoachHint("Step back", HintKind.FRAMING, 0.5f))
        assertStrip(false)
        say(CoachHint("Step into the frame", HintKind.NO_PERSON, 1f))
        assertStrip(true)
        assertTrue("nobody to cover", compose.onNodeWithText("Step into the picture").getBoundsInRoot().bottom <= before.bottom)
    }

    @Test
    fun `a tap on the name brings the poses back for a while`() {
        show(CameraActions())
        say(CoachHint("Raise your left hand", HintKind.POSE, 0.5f, BodyPart.LEFT_ARM))
        compose.onNode(hasText(state.ui.pose!!.name) and hasClickAction()).performClick()
        compose.waitForIdle()
        assertStrip(true)
        compose.onAllNodesWithText("Raise your left hand").assertCountEquals(0)
        compose.mainClock.advanceTimeBy(POSES_MILLIS + 500)
        compose.waitForIdle()
        assertStrip(false)
        compose.onNodeWithText("Raise your left hand").assertIsDisplayed()
    }

    @Test
    fun `nobody is told anything while somebody reads at the phone`() {
        val paused = mutableListOf<Boolean>()
        state = state.copy(showTip = true)
        show(CameraActions(setPaused = { paused += it }, dismissTip = { state = state.copy(showTip = false) }))
        say(CoachHint("Raise your left hand", HintKind.POSE, 0.5f, BodyPart.LEFT_ARM))
        compose.onAllNodesWithText("Raise your left hand").assertCountEquals(0)
        compose.onAllNodes(hasContentDescription("Take a photo")).assertCountEquals(0)
        tapText("Got it")
        compose.waitForIdle()
        compose.onNodeWithText("Raise your left hand").assertIsDisplayed()
        tap("Picture of ${state.ui.pose!!.name}. Show it large with the steps")
        compose.waitForIdle()
        compose.onAllNodesWithText("Raise your left hand").assertCountEquals(0)
        tap("Make the picture small again")
        compose.waitForIdle()
        assertEquals(listOf(true, false, true, false), paused)
    }

    @Test
    fun `without tracking a button sets the timer`() {
        ui { it.copy(detectorError = "x") }
        show(CameraActions(setTimer = { t -> ui { it.copy(timer = t) } }))
        tapText("Set timer")
        compose.waitForIdle()
        assertEquals(TimerOption.Delay(10), state.ui.timer)
        compose.onAllNodesWithText("Set timer").assertCountEquals(0)
    }

    // ------------------------------------------------------------------ controls

    @Test
    fun `nothing that would lose the photo works while it is being saved`() {
        val done = mutableListOf<String>()
        val leave = object : OnBackPressedCallback(true) { override fun handleOnBackPressed() { done += "leave" } }
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.addCallback(leave) }
        ui { it.copy(capturing = true) }
        show(CameraActions(back = { done += "close" }, openPhotos = { done += "photos" }, flipLens = { done += "lens" }, setAspect = { done += "shape" }))
        for (button in listOf("Close camera", "Your photos", "Switch camera")) compose.onNode(hasContentDescription(button)).assertIsNotEnabled()
        Espresso.pressBack()
        tap("More")
        compose.waitForIdle()
        compose.onNode(hasText(SceneAspect.RATIO_1_1.label) and hasClickAction()).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(emptyList<String>(), done)
        ui { it.copy(capturing = false) }
        compose.onNode(hasText(SceneAspect.RATIO_1_1.label) and hasClickAction()).performClick()
        Espresso.pressBack()
        compose.waitForIdle()
        Espresso.pressBack()
        assertEquals(listOf("shape", "leave"), done)
    }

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
        listOf("Take the photo for me", "Strict", "10 s", "Spoken help", "Picture", "Flip the pose").forEach {
            compose.onAllNodes(hasText(it) and hasClickAction())[0].performScrollTo().performClick()
            compose.waitForIdle()
        }
        val s = state.settings
        assertFalse(s.autoCapture)
        assertEquals(Strictness.STRICT, s.strictness)
        assertEquals(10, s.countdownSeconds)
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
        compose.onNodeWithText("Keeping in 4").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(REVIEW_MILLIS - 1500)
        compose.onNodeWithText("Keeping in 1").assertIsDisplayed()
        assertEquals(emptyList<String>(), done)
        compose.mainClock.advanceTimeBy(1500)
        assertEquals(listOf("keep"), done)
    }

    @Test
    fun `a screen reader gets all the time it needs`() {
        shadowOf(app.getSystemService(AccessibilityManager::class.java)).run { setEnabled(true); setTouchExplorationEnabled(true) }
        val done = mutableListOf<String>()
        showReview(handsFree = true, done)
        compose.mainClock.advanceTimeBy(REVIEW_MILLIS * 3)
        assertEquals(emptyList<String>(), done)
        compose.onNodeWithText("Keep this one?").assertIsDisplayed()
    }

    @Test
    fun `a photo taken with a finger says nothing about the next one`() {
        var ui by mutableStateOf(CameraUiState())
        lateinit var byHand: MutableState<Boolean>
        var countdown by mutableStateOf<Int?>(null)
        compose.setContent { byHand = rememberTakenByHand(ui, countdown) }
        fun next(change: CameraUiState.() -> CameraUiState) {
            ui = ui.change()
            compose.waitForIdle()
        }
        compose.waitForIdle()
        byHand.value = true
        next { copy(capturing = true) }
        next { copy(review = PhotoReview(Uri.parse("content://photo/1"), 90)) }
        next { copy(capturing = false) }
        assertTrue(byHand.value)
        next { copy(review = null) }
        assertFalse(byHand.value)
        // One that failed is over too.
        byHand.value = true
        next { copy(capturing = true) }
        next { copy(capturing = false) }
        assertFalse(byHand.value)
        // One that failed too fast to be seen here ends when the next countdown starts.
        byHand.value = true
        countdown = 3
        compose.waitForIdle()
        assertFalse(byHand.value)
    }

    @Test
    fun `a touch stops the clock`() {
        val done = mutableListOf<String>()
        showReview(handsFree = true, done)
        compose.onNodeWithContentDescription("The photo you just took").performTouchInput { down(center); up() }
        compose.mainClock.advanceTimeBy(REVIEW_MILLIS * 3)
        assertEquals(emptyList<String>(), done)
        tap("Share")
        tapText("Retake")
        assertEquals(listOf("share", "retake"), done)
    }

    @Test
    fun `a photo taken by hand waits`() {
        val done = mutableListOf<String>()
        showReview(handsFree = false, done)
        compose.mainClock.advanceTimeBy(REVIEW_MILLIS * 3)
        assertEquals(emptyList<String>(), done)
        tapText("Keep")
        assertEquals(listOf("keep"), done)
    }

    private companion object {
        const val REVIEW_MILLIS = REVIEW_SECONDS * 1000L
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
