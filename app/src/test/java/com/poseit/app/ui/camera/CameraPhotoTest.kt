package com.poseit.app.ui.camera

import androidx.lifecycle.ViewModelStore
import com.poseit.app.camera.Lens
import com.poseit.app.camera.PhotoNotSavedException
import com.poseit.app.camera.Photographer
import com.poseit.app.camera.SceneAspect
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.ui.gallery.FakeGallery
import kotlinx.coroutines.CompletableDeferred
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
import org.robolectric.annotation.Config
import java.io.IOException

/** What becomes of the photos: kept, taken again, or not there at all. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CameraPhotoTest : CameraBench() {

    private val gallery = FakeGallery.install()

    /** Every photo works and is saved in the gallery, under the address Android gives a new photo. */
    private fun savePhotos() {
        photographer = Photographer { _, onStarted ->
            onStarted()
            val id = gallery.rows.size + 1L
            gallery.rows += FakeGallery.Row(id, takenAt = id * 1000)
            photo(id)
        }
    }

    private fun message() = (runBlocking { vm.events.first { it is CameraEvent.Message } } as CameraEvent.Message).text

    private fun takeOne() {
        vm.onShutterPressed()
        settle { vm.ui.value.review != null }
        assertNotNull(vm.ui.value.review)
    }

    @Test
    fun `retake deletes the photo that was just taken`() {
        savePhotos()
        start()
        takeOne()
        assertEquals(1, gallery.rows.size)
        vm.deleteReviewed()
        settle { gallery.rows.isEmpty() }
        assertTrue(gallery.rows.isEmpty())
        assertNull(vm.ui.value.review)
    }

    @Test
    fun `a photo that can't be deleted is said to be still there`() {
        savePhotos()
        start()
        takeOne()
        gallery.rows[0] = gallery.rows[0].copy(mine = false)
        vm.deleteReviewed()
        settle { false }
        assertEquals("That photo couldn't be deleted. It's still in Photos.", message())
        assertEquals(1, gallery.rows.size)
    }

    @Test
    fun `pose, lens and shape are back after Android stopped the app`() {
        start()
        vm.selectPose(BuiltInPoses.byId("fun_star_jump"))
        vm.togglePoseMirror()
        vm.flipLens()
        vm.setAspect(SceneAspect.RATIO_1_1)
        settle { false }
        val again = newViewModel()
        settle { again.ui.value.poseLoaded }
        again.ui.value.run {
            assertEquals("fun_star_jump", pose?.id)
            assertTrue(poseMirrored)
            assertEquals(Lens.FRONT, lens)
            assertEquals(SceneAspect.RATIO_1_1, aspect)
        }
        vm.selectPose(null)
        settle { false }
        val plain = newViewModel()
        settle { plain.ui.value.poseLoaded }
        assertNull(plain.ui.value.pose)
        assertTrue(plain.ui.value.poseLoaded)
    }

    @Test
    fun `nothing gets between the shutter and the saved photo`() {
        val saved = CompletableDeferred<Unit>()
        photographer = Photographer { _, onStarted ->
            onStarted()
            saved.await()
            gallery.rows += FakeGallery.Row(1, takenAt = 1000)
            photo(1)
        }
        start()
        vm.onShutterPressed()
        settle { vm.ui.value.capturing }
        // Flipping or another shape would bind the camera anew, and leaving ends everything the screen has started.
        vm.flipLens()
        vm.setAspect(SceneAspect.RATIO_1_1)
        assertEquals(Lens.BACK, vm.ui.value.lens)
        assertEquals(SceneAspect.RATIO_3_4, vm.ui.value.aspect)
        assertTrue(vm.ui.value.capturing)
        vm.setActive(false)
        ViewModelStore().apply { put("camera", vm) }.clear()
        settle { false }
        saved.complete(Unit)
        settle { !vm.ui.value.capturing }
        assertEquals(1, gallery.rows.size)
        assertEquals(photo(1), vm.ui.value.lastPhoto)
    }

    @Test
    fun `a full phone is told about, and the photo is not tried again and again`() {
        var tries = 0
        photographer = Photographer { _, onStarted ->
            tries++
            onStarted()
            throw PhotoNotSavedException(IOException("No space left on device"))
        }
        val spoken = speech()
        start()
        watch(inPose, 12_000)
        assertEquals(1, tries)
        assertEquals("Photo not saved. Your phone's storage may be full.", message())
        assertTrue("$spoken", "Photo not saved. Your phone's storage may be full." in spoken.spokenTextList)
        assertEquals("No photo. Move, then try again", vm.coaching.value.hint?.text)
        assertNull(vm.ui.value.review)
        watch(standing, 1500)
        watch(inPose, 6000)
        assertEquals(2, tries)
    }

    @Test
    fun `stop works while a photo of the photoshoot is being taken`() {
        val saved = CompletableDeferred<Unit>()
        photographer = Photographer { _, _ ->
            saved.await()
            photo(1)
        }
        start()
        vm.setTimer(TimerOption.Photoshoot(shots = 5, intervalSeconds = 2))
        vm.onShutterPressed()
        watch(null, 4000)
        assertTrue(vm.ui.value.capturing)
        vm.onShutterPressed()
        settle { vm.session.value == null }
        saved.complete(Unit)
        watch(null, 4000)
        assertNull(vm.session.value)
        assertNull(vm.countdown.value)
        assertFalse(vm.ui.value.capturing)
    }

    @Test
    fun `a very slow phone takes the photo too`() {
        savePhotos()
        start()
        watch(inPose, 9000, every = 1122)
        assertEquals(1, gallery.rows.size)
    }
}
