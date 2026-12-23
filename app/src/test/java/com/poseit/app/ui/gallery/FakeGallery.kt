package com.poseit.app.ui.gallery

import android.app.PendingIntent
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import org.robolectric.Robolectric

/** Stands in for the phone's gallery (the "media" provider): the rows Poseit asks for, and deleting them. */
class FakeGallery : ContentProvider() {

    /** @param picture the asset a screen picture shows for it */
    data class Row(val id: Long, val takenAt: Long, val picture: String = "", val mine: Boolean = true)

    val rows = mutableListOf<Row>()

    /** Makes reading fail. */
    var broken = false

    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor {
        if (broken) throw IllegalStateException("broken")
        val columns = projection ?: arrayOf(MediaStore.MediaColumns._ID)
        val wanted = uri.lastPathSegment?.toLongOrNull()
        return MatrixCursor(columns).apply {
            rows.filter { wanted == null || it.id == wanted }.forEach { row ->
                addRow(
                    columns.map { column ->
                        when (column) {
                            MediaStore.MediaColumns._ID -> row.id
                            MediaStore.MediaColumns.DISPLAY_NAME -> "Poseit_${row.id}.jpg"
                            MediaStore.MediaColumns.DATE_TAKEN -> row.takenAt
                            MediaStore.MediaColumns.DATE_ADDED -> row.takenAt / 1000
                            MediaStore.MediaColumns.OWNER_PACKAGE_NAME -> if (row.mine) context!!.packageName else null
                            else -> 0
                        }
                    },
                )
            }
        }
    }

    override fun delete(uri: Uri, selection: String?, args: Array<String>?): Int {
        val row = rows.firstOrNull { it.id == uri.lastPathSegment?.toLongOrNull() } ?: return 0
        if (!row.mine) throw SecurityException("not yours")
        rows -= row
        return 1
    }

    /** MediaStore.createDeleteRequest. */
    override fun call(method: String, arg: String?, extras: Bundle?) =
        Bundle().apply { putParcelable("result", PendingIntent.getActivity(context, 0, Intent(), PendingIntent.FLAG_IMMUTABLE)) }

    override fun getType(uri: Uri) = "image/jpeg"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0

    companion object {
        fun install(): FakeGallery = Robolectric.buildContentProvider(FakeGallery::class.java).create("media").get()
    }
}
