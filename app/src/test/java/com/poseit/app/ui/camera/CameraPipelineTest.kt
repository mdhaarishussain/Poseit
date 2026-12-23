package com.poseit.app.ui.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.hardware.Sensor
import android.hardware.SensorManager
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.graphics.asAndroidBitmap
import com.poseit.app.detect.GuideImages
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.coach.CaptureState
import com.poseit.app.pose.dsl.pose
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.pose.match.HintKind
import com.poseit.app.pose.scene.OverlayTransform
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSensor
import org.robolectric.shadows.ShadowSensorManager
import java.io.File

/**
 * The view model as a whole, fed with people instead of camera frames. There is no camera and no pose model on the JVM,
 * which is a test of its own: neither may take the screen down.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CameraPipelineTest : CameraBench() {

    @Test
    fun `the guide goes to the person and the hint leads to the pose`() {
        val speech = speech()
        start()
        watch(standing, 2000)
        val guide = vm.transform.value
        assertTrue("$guide", guide.scale in 0.5f..0.7f && guide.offsetX > 0.03f)
        val percent = vm.scorePercent.value
        assertTrue("$percent", percent != null && percent < 80)
        val hint = vm.coaching.value.hint
        assertEquals(HintKind.POSE, hint?.kind)
        assertEquals("Left hand to your waist", hint?.text)

        watch(inPose, 2000)
        assertEquals(100, vm.scorePercent.value)
        assertEquals("Hold still", vm.coaching.value.hint?.text)

        // Everybody leaves: nothing about them stays on screen, and the guide goes home.
        watch(emptyList(), 3500)
        assertNull(vm.scorePercent.value)
        assertEquals("Step into the picture", vm.coaching.value.hint?.text)
        assertEquals("the voice says what the pill says", listOf("Left hand to your waist", "Hold still"), speech.spokenTextList.filterNot { it.length == 1 }.take(2))
        assertEquals("Step into the picture", speech.spokenTextList.last())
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
    fun `behind the tip there are no hints, no voice and no photo`() {
        val speech = speech()
        start()
        vm.setPaused(true)
        watch(standing, 2000)
        assertNull(vm.coaching.value.hint)
        watch(inPose, 5000)
        assertEquals(CaptureState.Idle, vm.capture.value)
        assertTrue("${speech.spokenTextList}", speech.spokenTextList.isEmpty())
        vm.setPaused(false)
        watch(inPose, 1000)
        assertTrue(vm.capture.value != CaptureState.Idle)
    }

    @Test
    fun `a screen reader is not talked over, but the countdown is spoken`() {
        shadowOf(app.getSystemService(AccessibilityManager::class.java)).setTouchExplorationEnabled(true)
        val speech = speech()
        start()
        watch(standing, 3000)
        assertTrue("${speech.spokenTextList}", speech.spokenTextList.isEmpty())
        vm.setTimer(TimerOption.Delay(3))
        vm.onShutterPressed()
        watch(standing, 2500)
        assertEquals(listOf("3", "2", "1"), speech.spokenTextList)
    }

    @Test
    fun `a phone on its side is to be stood up before it takes photos`() {
        val sensors = shadowOf(app.getSystemService(SensorManager::class.java))
        sensors.addSensor(ShadowSensor.newInstance(Sensor.TYPE_GRAVITY))
        fun hold(x: Float, y: Float) = repeat(20) {
            sensors.sendSensorEventToListeners(ShadowSensorManager.createSensorEvent(3, Sensor.TYPE_GRAVITY).apply { values[0] = x; values[1] = y; values[2] = 0f })
            ShadowLooper.idleMainLooper()
        }
        start()
        settle { false }
        hold(-9.8f, 0f)
        watch(inPose, 4000)
        assertEquals("Stand the phone upright", vm.coaching.value.hint?.text)
        assertEquals(CaptureState.Idle, vm.capture.value)
        hold(0f, 9.8f)
        watch(inPose, 2500)
        assertEquals("Hold still", vm.coaching.value.hint?.text)
        assertTrue(vm.capture.value != CaptureState.Idle)
    }

    @Test
    fun `a running timer goes on when another pose is picked`() {
        start()
        vm.setTimer(TimerOption.Delay(10))
        vm.onShutterPressed()
        watch(null, 2000)
        vm.selectPose(BuiltInPoses.byId("fun_star_jump"))
        watch(null, 1000)
        assertEquals(SessionInfo(1, 1), vm.session.value)
        assertTrue("${vm.countdown.value}", vm.countdown.value in 6..8)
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
        listOf("stand_hand_on_hip", "port_arms_crossed_smile", "couple_piggyback", "port_chin_on_hand").forEachIndexed { i, id ->
            val pose = BuiltInPoses.byId(id)!!
            val image = images.load(pose)
            val outline = image.outline?.asAndroidBitmap()
            assertNotNull(id, outline)
            assertNotNull(id, image.picture)
            assertEquals(540, minOf(outline!!.width, outline.height))
            assertEquals(pose.frameAspect, outline.width.toFloat() / outline.height, 0.01f)
            assertTrue("the second time from memory", images.cached(pose) === image)
            canvas.drawBitmap(outline, null, Rect(i * 300, 0, i * 300 + 300, 400), null)
        }
        File("build/screenshots").mkdirs()
        File("build/screenshots/engine_guides.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val drawn = pose("d", "D", PoseCategory.STANDING) { figure { } }.copy(source = PoseSource.DRAWN)
        assertNull(images.load(drawn).outline)
    }
}
