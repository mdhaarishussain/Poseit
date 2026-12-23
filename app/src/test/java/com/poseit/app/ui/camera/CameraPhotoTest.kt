package com.poseit.app.ui.camera

import com.poseit.app.camera.Lens
import com.poseit.app.camera.Photographer
import com.poseit.app.camera.SceneAspect
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.ui.gallery.FakeGallery
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
}
