package com.poseit.app.camera

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileNotFoundException

/** A photo that has to be taken twice is saved once. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhotoShotsTest {

    private val gallery = Robolectric.buildContentProvider(Gallery::class.java).create("media").get()
    private val saver = PhotoSaver(ApplicationProvider.getApplicationContext())

    private val taken = mutableListOf<String>()

    /** A shot that writes its [name] after [millis], or nothing ever. */
    private fun shot(name: String, millis: Long?) = Shot(limitMs = 5_000) { file ->
        taken += name
        if (millis == null) awaitCancellation()
        delay(millis)
        file.writeText(name)
        true
    }

    @Test
    fun `a photo that arrives in time is the only one taken`() = runTest {
        assertEquals("first", firstPhoto(saver.folder, shot("first", 3_000), shot("second", 100))?.readText())
        assertEquals(listOf("first"), taken)
        assertEquals(3_000, currentTime)
    }

    @Test
    fun `a photo that doesn't arrive is taken once more`() = runTest {
        assertEquals("second", firstPhoto(saver.folder, shot("first", null), shot("second", 100))?.readText())
        assertEquals(listOf("first", "second"), taken)
        assertEquals(5_100, currentTime)
    }

    @Test
    fun `a failed shot isn't waited for`() = runTest {
        val failed = Shot(5_000) { taken += "failed"; false }
        assertEquals("second", firstPhoto(saver.folder, failed, shot("second", 100))?.readText())
        assertEquals(100, currentTime)
    }

    @Test
    fun `without any photo there is none`() = runTest {
        assertNull(firstPhoto(saver.folder, shot("first", null), shot("second", null)))
        assertEquals(10_000, currentTime)
    }

    @Test
    fun `what trying again can't help is told at once`() = runTest {
        val full = Shot(5_000) { throw IllegalStateException("no space left") }
        val result = runCatching { firstPhoto(saver.folder, full, shot("second", 100)) }
        assertEquals("no space left", result.exceptionOrNull()?.message)
        assertEquals(emptyList<String>(), taken)
    }

    /** The camera doesn't know that the first shot was given up and writes it all the same, before or after the second. */
    @Test
    fun `a late first photo isn't saved too`() = runTest {
        for (late in listOf(5_050L, 9_000L)) {
            gallery.photos.clear()
            val written = CompletableDeferred<File>()
            val first = Shot(5_000) { file ->
                backgroundScope.launch {
                    delay(late)
                    runCatching { file.writeText("first") }
                    written.complete(file)
                }
                awaitCancellation()
            }
            saver.save(firstPhoto(saver.folder, first, shot("second", 100))!!)
            advanceUntilIdle()
            written.await()
            assertEquals(listOf("second"), gallery.photos.values.map { it.file.readText() })
        }
    }

    @Test
    fun `a saved photo is complete, visible and leaves nothing behind`() {
        val picture = File(saver.folder.apply { mkdirs() }, "a.jpg").apply { writeText("picture") }
        File(saver.folder, "leftover.tmp").writeText("late")
        val uri = saver.save(picture)
        val photo = gallery.photos.getValue(uri.lastPathSegment!!.toInt())
        assertEquals("picture", photo.file.readText())
        assertEquals("Pictures/Poseit", photo.values[MediaStore.MediaColumns.RELATIVE_PATH])
        assertEquals("hidden until it is complete, then not", listOf(1, 0), photo.pending)
        assertFalse(saver.folder.exists())
    }

    @Test
    fun `half a photo doesn't stay in the gallery`() {
        gallery.full = true
        val picture = File(saver.folder.apply { mkdirs() }, "a.jpg").apply { writeText("picture") }
        assertThrows(FileNotFoundException::class.java) { saver.save(picture) }
        assertTrue(gallery.photos.isEmpty())
    }

    /** The phone's "media" provider as far as saving a photo goes. */
    class Gallery : ContentProvider() {
        class Photo(val values: Map<String, Any?>, val file: File, val pending: MutableList<Int?>)

        val photos = mutableMapOf<Int, Photo>()
        var full = false
        private var last = 0

        override fun onCreate() = true

        override fun insert(uri: Uri, values: ContentValues?): Uri {
            val all = values!!.keySet().associateWith { values[it] }
            photos[++last] = Photo(all, File.createTempFile("photo", ".jpg"), mutableListOf(values.getAsInteger(MediaStore.MediaColumns.IS_PENDING)))
            return Uri.withAppendedPath(uri, "$last")
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            if (full) throw FileNotFoundException("full")
            return ParcelFileDescriptor.open(photos.getValue(uri.lastPathSegment!!.toInt()).file, ParcelFileDescriptor.parseMode(mode))
        }

        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?): Int {
            photos.getValue(uri.lastPathSegment!!.toInt()).pending += values!!.getAsInteger(MediaStore.MediaColumns.IS_PENDING)
            return 1
        }

        override fun delete(uri: Uri, selection: String?, args: Array<String>?) = if (photos.remove(uri.lastPathSegment!!.toInt()) != null) 1 else 0
        override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor? = null
        override fun getType(uri: Uri) = "image/jpeg"
    }
}
