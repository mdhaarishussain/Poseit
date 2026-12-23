package com.poseit.app.camera

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.poseit.app.data.PhotoRepository
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One try at a photo: [expose] writes it to the file and says whether it is there. After [limitMs] it is given up. */
internal class Shot(val limitMs: Long, val expose: suspend (File) -> Boolean)

/**
 * The first of [shots] that gives a photo; null when none does. The next one is only taken when the one before failed or
 * took too long. Every shot has a file of its own in [folder], and one that arrives after it was given up is never looked
 * at, so a photo that had to be taken twice still ends up in the gallery once.
 */
internal suspend fun firstPhoto(folder: File, vararg shots: Shot): File? {
    folder.mkdirs()
    for (shot in shots) {
        val file = File.createTempFile("shot", ".jpg", folder)
        if (withTimeoutOrNull(shot.limitMs) { shot.expose(file) } == true) return file
    }
    return null
}

/** Puts photos into the phone's gallery, under Pictures/Poseit. */
internal class PhotoSaver(private val context: Context) {

    /** Where the camera writes a photo before it is saved. */
    val folder = File(context.cacheDir, "shots")

    /** Moves [picture] into the gallery and clears [folder] of anything else that arrived there. Blocking. */
    fun save(picture: File): Uri = try {
        val resolver = context.contentResolver
        val uri = resolver.insert(collection, newPhoto()) ?: throw IOException("The gallery didn't take the photo")
        try {
            val target = resolver.openOutputStream(uri) ?: throw IOException("The gallery didn't open $uri")
            target.use { out -> picture.inputStream().use { it.copyTo(out) } }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            }
        } catch (e: Exception) {
            // Not half a photo in the gallery.
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        uri
    } finally {
        folder.deleteRecursively()
    }

    /** The phone's own storage: on some phones an SD card can't be written to through the general collection. */
    private val collection: Uri
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

    private fun newPhoto(): ContentValues {
        val now = System.currentTimeMillis()
        val name = "Poseit_" + SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(now)) + ".jpg"
        return ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_TAKEN, now)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/${PhotoRepository.ALBUM}")
                put(MediaStore.MediaColumns.IS_PENDING, 1) // hidden until it is complete
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), PhotoRepository.ALBUM)
                if (!dir.exists() && !dir.mkdirs()) Log.w("PhotoSaver", "Couldn't create $dir")
                @Suppress("DEPRECATION")
                put(MediaStore.MediaColumns.DATA, File(dir, name).absolutePath)
            }
        }
    }
}
