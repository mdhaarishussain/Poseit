package com.poseit.app.camera

import android.view.Surface
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhoneStanceTest {

    private val stance = PhoneStance()

    private fun hold(roll: Float, at: Long, pitch: Float = 0f) = stance.update(DeviceTilt(roll, pitch), at)

    @Test
    fun `a phone on its side is noticed after a second`() {
        hold(roll = 50f, at = 0)
        assertEquals("a tilted phone is no lying one", 0, stance.quarterTurns)
        hold(roll = 88f, at = 1_000)
        assertEquals("the photo is turned at once", 1, stance.quarterTurns)
        assertFalse(stance.isOnItsSide(1_500))
        assertTrue(stance.isOnItsSide(2_000))
        hold(roll = 45f, at = 3_000)
        assertTrue("no flickering in between", stance.isOnItsSide(3_000))
        hold(roll = 5f, at = 4_000)
        assertFalse(stance.isOnItsSide(9_000))
        hold(roll = -95f, at = 10_000)
        assertEquals(3, stance.quarterTurns)
        hold(roll = 178f, at = 11_000)
        assertEquals(2, stance.quarterTurns)
    }

    @Test
    fun `the roll of a phone held flat over somebody means nothing`() {
        hold(roll = 100f, at = 0, pitch = 85f)
        assertEquals(0, stance.quarterTurns)
    }

    @Test
    fun `photos are turned against the phone`() {
        assertEquals(Surface.ROTATION_0, turnedRotation(Surface.ROTATION_0, 0))
        assertEquals("the left side is up", Surface.ROTATION_270, turnedRotation(Surface.ROTATION_0, 1))
        assertEquals(Surface.ROTATION_90, turnedRotation(Surface.ROTATION_0, 3))
        assertEquals("a tablet that is upright on its side", Surface.ROTATION_0, turnedRotation(Surface.ROTATION_90, 1))
    }

    @Test
    fun `the camera stays on for the photo when the screen goes`() {
        val screen = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        screen.lifecycle.currentState = Lifecycle.State.RESUMED
        val camera = CameraLifecycle(screen)
        assertEquals(Lifecycle.State.RESUMED, camera.lifecycle.currentState)
        camera.held = true
        screen.lifecycle.currentState = Lifecycle.State.CREATED
        assertEquals(Lifecycle.State.RESUMED, camera.lifecycle.currentState)
        camera.held = false
        assertEquals(Lifecycle.State.CREATED, camera.lifecycle.currentState)
        screen.lifecycle.currentState = Lifecycle.State.RESUMED
        assertEquals(Lifecycle.State.RESUMED, camera.lifecycle.currentState)
        screen.lifecycle.currentState = Lifecycle.State.DESTROYED
        assertEquals(Lifecycle.State.DESTROYED, camera.lifecycle.currentState)
    }
}
