package com.poseit.app.data

import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.poseit.app.PoseitApp
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.io.PoseJson
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.ui.editor.EditorEvent
import com.poseit.app.ui.editor.PoseEditorViewModel
import com.poseit.app.ui.settings.SettingsViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

/** The user's own poses are never lost: not by saving too early, not with a damaged file, not by an empty backup. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PoseRepositoryTest {

    private val app: PoseitApp get() = ApplicationProvider.getApplicationContext()
    private val file get() = File(app.filesDir, "custom_poses.json")
    private val damaged get() = File(app.filesDir, "custom_poses.bad.json")
    private val refs get() = File(app.filesDir, "refs").apply { mkdirs() }

    private fun own(id: String) = PoseTemplate(id, "Pose $id", PoseCategory.CUSTOM, BuiltInPoses.all.first().figures, source = PoseSource.DRAWN, createdAt = 1)

    /** Enough poses that reading them takes longer than the call right after the start. */
    private val many = List(200) { own("custom_$it") }

    /** A repository as after the app was started again, asked before it has read its file. */
    private fun justStarted() = PoseRepository(app)

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out waiting for $what" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    @Test
    fun savingAndDeletingRightAfterTheStart_keepsTheOthers() = runBlocking {
        file.writeText(PoseJson.encode(many))
        justStarted().saveCustom(own("new"))
        assertEquals(201, PoseJson.decode(file.readText()).size)
        justStarted().deleteCustom("new")
        assertEquals(many, PoseJson.decode(file.readText()))
        assertFalse("a whole file needs no second copy", damaged.exists())
    }

    @Test
    fun aBackupRightAfterTheStart_holdsEveryPose_andAnEmptyOneOverwritesNothing() {
        val picked = Uri.parse("content://com.example.files/backup.json")
        val written = ByteArrayOutputStream()
        var opened = 0
        shadowOf(app.contentResolver).registerOutputStreamSupplier(picked) { opened++; written }
        fun export() = runBlocking {
            val settings = SettingsViewModel(app.container.settingsRepository, justStarted(), app.contentResolver)
            settings.exportTo(picked)
            waitUntil("the backup") { !settings.busy.value }
            settings.messages.first()
        }

        assertEquals("You haven't made any poses yet", export())
        assertEquals("the older backup was opened for writing", 0, opened)

        file.writeText(PoseJson.encode(many))
        assertEquals("Exported 200 poses", export())
        assertEquals(many, PoseJson.decode(written.toString("UTF-8")))
    }

    @Test
    fun aDamagedFile_isKeptBeforeTheNextSaveReplacesIt() = runBlocking {
        val whole = PoseJson.encode(many)
        listOf(whole.dropLast(5_000), "\u0000".repeat(whole.length)).forEach { broken ->
            file.writeText(broken)
            justStarted().saveCustom(own("new"))
            assertEquals(listOf("new"), PoseJson.decode(file.readText()).map { it.id })
            assertEquals("each damaged file has a copy", 1, copies().count { it.readText() == broken })
        }

        // One pose of a newer version: the others still work, and it isn't thrown away.
        val newer = whole.replaceFirst("\"CUSTOM\"", "\"UNDERWATER\"")
        file.writeText(newer)
        assertEquals(199, justStarted().loadedCustomPoses().size)
        assertEquals(199, justStarted().loadedCustomPoses().size)
        assertEquals("one copy, however often the app starts", 1, copies().count { it.readText() == newer })
        assertEquals(3, copies().size)
    }

    private fun copies() = app.filesDir.listFiles().orEmpty().filter { it.name.endsWith(damaged.name) }

    @Test
    fun imagesAreFoundAfterAMove_andGoneAfterARestoreFromTheCloud() = runBlocking {
        File(refs, "moved.jpg").writeText("photo")
        val old = "/data/user/10/com.poseit.app/files/refs"
        val moved = own("a").copy(source = PoseSource.FROM_PHOTO, referenceImage = "$old/moved.jpg", outlineImage = "$old/left_behind.png")
        file.writeText(PoseJson.encode(listOf(moved)))
        val pose = justStarted().loadedCustomPoses().single()
        assertEquals(File(refs, "moved.jpg").absolutePath, pose.referenceImage)
        assertNull(pose.outlineImage)
    }

    // ---- a pose from a photo, changed in the editor

    private fun fromPhoto(id: String): PoseTemplate {
        fun image(name: String) = File(refs, name).apply { writeText(name) }.absolutePath
        return own(id).copy(source = PoseSource.FROM_PHOTO, referenceImage = image("$id.jpg"), outlineImage = image("${id}_outline.png"))
    }

    private fun edit(poses: PoseRepository, id: String, change: PoseEditorViewModel.() -> Unit) {
        val editor = PoseEditorViewModel(poses, id)
        waitUntil("the editor") { !editor.loading }
        editor.change()
        editor.save("Renamed", PoseCategory.CUSTOM, emptySet(), asNew = false)
        waitUntil("the save") { !editor.saving }
        assertEquals(EditorEvent.Saved(id, "Changes saved"), runBlocking { editor.events.first() })
    }

    @Test
    fun changedFigures_loseTheOldOutline_butANewNameDoesNot() = runBlocking {
        val poses = app.container.poseRepository
        val original = fromPhoto("photo")
        poses.saveCustom(original)
        edit(poses, "photo") {}
        assertEquals(original.copy(name = "Renamed"), poses.pose("photo"))
        assertTrue(File(original.outlineImage!!).exists())

        edit(poses, "photo") { mirrorSelected() }
        val changed = poses.pose("photo")!!
        assertNull(changed.outlineImage)
        assertNull("the photo shows another pose now", changed.guidePhoto)
        assertEquals("it stays the pose's picture", original.referenceImage, changed.referenceImage)
        assertFalse(File(original.outlineImage!!).exists())
        assertTrue(File(original.referenceImage!!).exists())
    }

    @Test
    fun anOutlineThatAnotherPoseUses_stays() = runBlocking {
        val poses = app.container.poseRepository
        val original = fromPhoto("shared")
        poses.saveCustom(original)
        poses.saveCustom(original.copy(id = "shared-imported"))
        edit(poses, "shared") { mirrorSelected() }
        assertTrue(File(original.outlineImage!!).exists())
        poses.deleteCustom("shared-imported")
        assertFalse(File(original.outlineImage!!).exists())
        assertTrue("the changed pose still shows it", File(original.referenceImage!!).exists())
    }
}
