package com.poseit.app.ui.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.core.app.ApplicationProvider
import com.poseit.app.PoseitApp
import com.poseit.app.camera.SceneAspect
import com.poseit.app.detect.DetectionResult
import com.poseit.app.detect.GuideImages
import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.coach.CaptureState
import com.poseit.app.pose.dsl.pose
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.pose.match.HintKind
import com.poseit.app.pose.scene.OverlayTransform
import com.poseit.app.pose.scene.SceneMapping
import com.poseit.app.review.CrashCollector
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.time.Duration

/**
 * The view model as a whole, fed with people instead of camera frames. There is no camera and no pose model on the JVM,
 * which is a test of its own: neither may take the screen down.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30, 35])
class CameraPipelineTest {

    @get:Rule
    val crashes = CrashCollector()

    private val app: PoseitApp = ApplicationProvider.getApplicationContext()
    private val template = BuiltInPoses.byId("stand_hand_on_hip")!!
    private val vm = CameraViewModel(app, app.container.settingsRepository, app.container.poseRepository, app.container.photoRepository, template.id)

    @After
    fun tearDown() {
        vm.setActive(false)
        crashes.assertNoCrashes()
    }

    private fun detected(s: Skeleton) = Skeleton(s.points, s.points.keys.associateWith { minOf(0.95f, s.visibility[it] ?: 1f) })

    private val inPose = OverlayTransform(0.15f, 0.08f, 0.6f).let { t -> SceneMapping.templateToScene(template, 0.75f, t).map(::detected) }
    private val standing = pose("s", "S", PoseCategory.STANDING) { figure(cx = 0.6f, bodyHeight = 0.5f) { } }.figures.map(::detected)

    private var frame = 0L

    /** Runs the clock for [millis], with [people] in view (null = the detector says nothing). */
    private fun watch(people: List<Skeleton>?, millis: Long) = runBlocking {
        repeat((millis / 66).toInt()) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(66))
            if (people != null) withContext(vm.pipeline) { vm.onDetection(DetectionResult(people, ++frame * 66, 20, 0.75f)) }
            // The ticker of the view model runs in real time.
            Thread.sleep(36)
            ShadowLooper.idleMainLooper()
        }
    }

    private fun start() {
        repeat(100) {
            ShadowLooper.idleMainLooper()
            if (vm.ui.value.poseLoaded) return@repeat
            Thread.sleep(20)
        }
        assertEquals(template.id, vm.ui.value.pose?.id)
        vm.setActive(true)
    }

    @Test
    fun `the guide goes to the person and the hint leads to the pose`() {
        start()
        watch(standing, 2000)
        val guide = vm.transform.value
        assertTrue("$guide", guide.scale in 0.5f..0.7f && guide.offsetX > 0.03f)
        val percent = vm.scorePercent.value
        assertTrue("$percent", percent != null && percent < 80)
        val hint = vm.coaching.value.hint
        assertEquals(HintKind.POSE, hint?.kind)

        watch(inPose, 2000)
        assertEquals(100, vm.scorePercent.value)
        assertEquals("Hold still", vm.coaching.value.hint?.text)

        // Everybody leaves: nothing about them stays on screen, and the guide goes home.
        watch(emptyList(), 3500)
        assertNull(vm.scorePercent.value)
        assertEquals("Point the phone at them", vm.coaching.value.hint?.text)
        assertEquals(OverlayTransform.IDENTITY, vm.transform.value)
        watch(null, 3000)
        assertNull(vm.coaching.value.hint)
        assertTrue(vm.live.value.people.isEmpty())
    }

    @Test
    fun `a guide moved by hand stays there until it is asked to follow again`() {
        start()
        watch(standing, 1500)
        val placed = OverlayTransform(-0.2f, 0f, 1.2f)
        vm.updateTransform { placed }
        assertFalse(vm.ui.value.autoFit)
        watch(standing, 1500)
        assertEquals(placed, vm.transform.value)
        vm.setAutoFit(true)
        watch(standing, 1500)
        assertTrue("${vm.transform.value}", vm.transform.value.scale < 0.7f)
        // Another pose: follow again.
        vm.updateTransform { placed }
        vm.selectPose(BuiltInPoses.byId("fun_star_jump"))
        assertTrue(vm.ui.value.autoFit)
    }

    @Test
    fun `without a camera the timer counts down, says it did not work and is ready again`() {
        start()
        vm.setTimer(TimerOption.Delay(3))
        vm.onShutterPressed()
        watch(null, 400)
        assertEquals(3, vm.countdown.value)
        assertEquals(SessionInfo(1, 1), vm.session.value)
        watch(null, 3400)
        val message = runBlocking { vm.events.first { it is CameraEvent.Message } } as CameraEvent.Message
        assertEquals("That photo didn't work. Try again.", message.text)
        watch(null, 3000)
        assertNull(vm.ui.value.review)
        assertFalse(vm.ui.value.capturing)
        assertEquals(CaptureState.Idle, vm.capture.value)
        assertNull(vm.session.value)
    }

    @Test
    fun `the ring is full exactly when the pose is good enough`() {
        assertEquals(100, CameraViewModel.percentOf(0.68f, 0.68f))
        assertEquals(99, CameraViewModel.percentOf(0.679f, 0.68f))
        assertEquals(50, CameraViewModel.percentOf(0.34f, 0.68f))
        assertEquals(100, CameraViewModel.percentOf(1f, 0.68f))
        assertEquals(0, CameraViewModel.percentOf(0f, 0.68f))
    }

    @Test
    fun `every built-in pose has a guide made from its picture`() = runBlocking {
        val images = GuideImages(app)
        val sheet = Bitmap.createBitmap(4 * 300, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { drawColor(Color.rgb(120, 110, 100)) }
        listOf("stand_hand_on_hip", "sit_crossed_legs", "couple_piggyback", "port_chin_on_hand").forEachIndexed { i, id ->
            val pose = BuiltInPoses.byId(id)!!
            val image = images.load(pose)
            val outline = image.outline?.asAndroidBitmap()
            assertNotNull(id, outline)
            assertNotNull(id, image.picture)
            assertEquals(540, minOf(outline!!.width, outline.height))
            assertEquals(pose.frameAspect, outline.width.toFloat() / outline.height, 0.01f)
            assertTrue("the second time from memory", images.cached(pose) === image)
            canvas.drawBitmap(outline, null, android.graphics.Rect(i * 300, 0, i * 300 + 300, 400), null)
        }
        File("build/screenshots").mkdirs()
        File("build/screenshots/engine_guides.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val drawn = pose("d", "D", PoseCategory.STANDING) { figure { } }.copy(source = com.poseit.app.pose.PoseSource.DRAWN)
        assertNull(images.load(drawn).outline)
    }

    @Test
    fun `nothing is measured on a face that is not there`() {
        assertNull(FrameAnalysis.faceBox(standing.single().copy(visibility = Joint.entries.associateWith { 0f }), SceneAspect.RATIO_3_4.ratio))
    }
}
