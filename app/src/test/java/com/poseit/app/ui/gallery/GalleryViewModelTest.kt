package com.poseit.app.ui.gallery

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.poseit.app.data.PhotoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Reading, picking and deleting photos, against a stand-in for the phone's gallery. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GalleryViewModelTest {

    private val gallery = FakeGallery.install()
    private val events = mutableListOf<GalleryEvent>()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private lateinit var viewModel: GalleryViewModel

    private val shown get() = viewModel.state.value.photos.map { it.uri.lastPathSegment!!.toLong() }

    @Before
    fun open() {
        gallery.rows += (1L..4L).map { FakeGallery.Row(it, takenAt = 1_000_000_000_000 + it) }
        viewModel = GalleryViewModel(PhotoRepository(ApplicationProvider.getApplicationContext<Application>()))
        scope.launch { viewModel.events.collect { events += it } }
    }

    @After
    fun close() = scope.cancel()

    private fun load() {
        viewModel.refresh()
        until { !viewModel.state.value.loading }
    }

    private fun until(condition: () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(10)
        }
        throw AssertionError("waited too long; events: $events, state: ${viewModel.state.value}")
    }

    @Test
    fun newestFirst() {
        load()
        assertEquals(listOf(4L, 3L, 2L, 1L), shown)
    }

    @Test
    fun aFailedReadIsNotAnEmptyGallery() {
        gallery.broken = true
        load()
        assertTrue(viewModel.state.value.failed)
        gallery.broken = false
        viewModel.refresh()
        until { shown.size == 4 }
        assertFalse(viewModel.state.value.failed)
    }

    @Test
    fun aDeletedPhotoComesBackWithUndo() {
        load()
        val photo = viewModel.state.value.photos[1]
        viewModel.delete(listOf(photo))
        until { shown == listOf(4L, 2L, 1L) }
        assertEquals(GalleryEvent.OfferUndo(listOf(photo)), events.single())
        assertEquals("still in the phone's gallery", 4, gallery.rows.size)
        viewModel.undoDelete(listOf(photo))
        until { shown == listOf(4L, 3L, 2L, 1L) }
    }

    @Test
    fun severalAreDeletedForGoodOnceUndoIsOver() {
        load()
        viewModel.startSelection(viewModel.state.value.photos[0])
        viewModel.toggle(viewModel.state.value.photos[2])
        until { viewModel.state.value.selected.size == 2 }
        val picked = viewModel.state.value.selected
        viewModel.delete(picked)
        until { shown == listOf(3L, 1L) }
        assertNull(viewModel.state.value.selection)
        viewModel.finishDelete(picked)
        until { gallery.rows.size == 2 }
        load()
        assertEquals(listOf(3L, 1L), shown)
    }

    @Test
    fun theSystemAsksOnceForPhotosFromAnEarlierInstall() {
        gallery.rows[0] = gallery.rows[0].copy(mine = false)
        load()
        val photos = viewModel.state.value.photos
        assertTrue(viewModel.systemAsksFor(photos))
        assertFalse(viewModel.systemAsksFor(photos.take(2)))
        viewModel.delete(photos)
        until { events.isNotEmpty() }
        assertTrue("${events.single()}", events.single() is GalleryEvent.AskSystem)
        viewModel.onSystemAnswer(allowed = false)
        until { true }
        assertEquals("refused: nothing changes", 4, shown.size)
        viewModel.delete(photos)
        until { events.size == 2 }
        viewModel.onSystemAnswer(allowed = true)
        until { shown.isEmpty() }
    }

    @Test
    fun aDayIsPickedAndDroppedAsOne() {
        load()
        val photos = viewModel.state.value.photos
        viewModel.startSelection()
        viewModel.toggleAll(photos.take(3))
        until { viewModel.state.value.selected.size == 3 }
        viewModel.toggleAll(photos.take(2))
        until { viewModel.state.value.selected == listOf(photos[2]) }
        viewModel.endSelection()
        until { viewModel.state.value.selection == null }
    }
}
