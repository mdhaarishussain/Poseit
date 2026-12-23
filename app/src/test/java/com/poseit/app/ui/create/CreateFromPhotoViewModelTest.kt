package com.poseit.app.ui.create

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.poseit.app.PoseitApp
import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseTag
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.Vec2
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/** From a picked photo to a saved pose, with recorded detections in place of the native model. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CreateFromPhotoViewModelTest {

    private val app: PoseitApp get() = ApplicationProvider.getApplicationContext()

    private fun viewModel(kept: SavedStateHandle = SavedStateHandle(), find: (Bitmap) -> List<PhotoPerson>?) =
        CreateFromPhotoViewModel(app, app.container.poseRepository, find, kept)

    private fun uriOf(photo: Bitmap): Uri {
        val bytes = ByteArrayOutputStream().also { photo.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val uri = Uri.parse("content://com.example.photos/picked/${bytes.size}")
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { ByteArrayInputStream(bytes) }
        return uri
    }

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out waiting for $what" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    /** Picks the photo [id], in which its recorded people are found. */
    private fun review(id: String): CreateFromPhotoViewModel {
        val viewModel = viewModel { PhotoPeopleFixture.people(id) }
        viewModel.onPhotoPicked(uriOf(PhotoPeopleFixture.photo(app, id)))
        waitUntil("the review") { viewModel.state.step == CreateStep.REVIEW }
        return viewModel
    }

    private fun CreateFromPhotoViewModel.saved(): PoseTemplate {
        save()
        assertTrue(state.saving)
        waitUntil("the saved pose") { app.container.poseRepository.customPoses.value.isNotEmpty() }
        return app.container.poseRepository.customPoses.value.single()
    }

    private fun problem(find: (Bitmap) -> List<PhotoPerson>?): CreateFromPhotoViewModel {
        val viewModel = viewModel(find = find)
        viewModel.onPhotoPicked(uriOf(Bitmap.createBitmap(30, 40, Bitmap.Config.ARGB_8888)))
        waitUntil("the problem") { viewModel.state.step == CreateStep.PROBLEM }
        return viewModel
    }

    @Test
    fun aPerson_isFoundNamedAndSaved() {
        val viewModel = review(PhotoPeopleFixture.WALKING)
        assertEquals(setOf(0), viewModel.state.selected)
        assertNotNull("the person should stand out from the photo", viewModel.state.cutout)
        assertEquals("My pose 1", viewModel.name)
        viewModel.name = "  Park walk "
        viewModel.category = PoseCategory.WALKING
        viewModel.tags = setOf(PoseTag.NATURE)

        val pose = viewModel.saved()
        assertEquals("Park walk", pose.name)
        assertEquals(PoseCategory.WALKING, pose.category)
        assertEquals(setOf(PoseTag.NATURE), pose.tags)
        assertEquals(1, pose.personCount)
        assertTrue(File(pose.referenceImage!!).length() > 0)
        assertTrue(File(pose.outlineImage!!).length() > 0)
    }

    @Test
    fun someoneLeftOut_isNeitherInThePoseNorInTheOutline() {
        val viewModel = review(PhotoPeopleFixture.COUPLE)
        assertEquals(setOf(0, 1), viewModel.state.selected)
        val both = viewModel.state.cutout
        viewModel.togglePerson(0)
        assertEquals(setOf(1), viewModel.state.selected)
        waitUntil("the new cut-out") { viewModel.state.cutout !== both }
        viewModel.togglePerson(1)
        assertEquals("the last person stays", setOf(1), viewModel.state.selected)

        val pose = viewModel.saved()
        assertEquals(1, pose.personCount)
        val outline = BitmapFactory.decodeFile(pose.outlineImage)
        fun linePixels(columns: IntRange) = columns.sumOf { x -> (0 until outline.height).count { y -> outline.getPixel(x, y) ushr 24 > 200 } }
        // She stands on the left, he on the right.
        assertEquals(0, linePixels(0 until outline.width / 3))
        assertTrue(linePixels(outline.width / 2 until outline.width) > 500)
    }

    @Test
    fun anEmptyName_becomesTheSuggestedOne() {
        val viewModel = review(PhotoPeopleFixture.WALKING)
        viewModel.name = " "
        assertEquals("My pose 1", viewModel.saved().name)
    }

    @Test
    fun problems_areToldApart() {
        assertEquals(CreateProblem.NOBODY, problem { emptyList() }.state.problem)
        val arm = Skeleton(mapOf(Joint.LEFT_ELBOW to Vec2(0f, 0.5f), Joint.LEFT_WRIST to Vec2(0.1f, 0.6f), Joint.LEFT_HAND to Vec2(0.1f, 0.7f)))
        assertEquals(CreateProblem.CUT_OFF, problem { listOf(PhotoPerson(arm, null)) }.state.problem)
        val face = Skeleton(Joint.FACE.associateWith { Vec2(0.5f, 0.5f) })
        assertEquals(CreateProblem.CUT_OFF, problem { listOf(PhotoPerson(face, null)) }.state.problem)

        val unreadable = viewModel { emptyList() }
        unreadable.onPhotoPicked(Uri.parse("content://com.example.photos/gone"))
        waitUntil("the problem") { unreadable.state.step == CreateStep.PROBLEM }
        assertEquals(CreateProblem.UNREADABLE, unreadable.state.problem)
        assertNull(unreadable.state.photo)
    }

    @Test
    fun bodyTrackingThatFailed_canBeTriedAgainWithTheSamePhoto() {
        var works = false
        val viewModel = problem { if (works) PhotoPeopleFixture.people(PhotoPeopleFixture.WALKING) else null }
        assertEquals(CreateProblem.NO_TRACKING, viewModel.state.problem)
        works = true
        viewModel.retry()
        waitUntil("the review") { viewModel.state.step == CreateStep.REVIEW }
        assertFalse(viewModel.state.saving)
    }

    /** The phone closes the app in the background: a new view model gets what the old one kept, and nothing else. */
    @Test
    fun photoChoiceAndName_surviveTheAppBeingClosed() {
        val kept = SavedStateHandle()
        val before = viewModel(kept) { PhotoPeopleFixture.people(PhotoPeopleFixture.COUPLE) }
        before.onPhotoPicked(uriOf(PhotoPeopleFixture.photo(app, PhotoPeopleFixture.COUPLE)))
        waitUntil("the review") { before.state.step == CreateStep.REVIEW }
        before.togglePerson(0)
        before.name = "On the bridge"
        before.category = PoseCategory.WALKING
        before.tags = setOf(PoseTag.CITY)

        val after = viewModel(kept) { PhotoPeopleFixture.people(PhotoPeopleFixture.COUPLE) }
        waitUntil("the review again") { after.state.step == CreateStep.REVIEW }
        assertEquals(before.state.photo!!.width to before.state.photo!!.height, after.state.photo!!.width to after.state.photo!!.height)
        assertEquals(setOf(1), after.state.selected)
        assertEquals("On the bridge", after.name)
        assertEquals(PoseCategory.WALKING, after.category)
        assertEquals(setOf(PoseTag.CITY), after.tags)
        assertEquals(1, after.saved().personCount)
    }

    @Test
    fun withoutItsPhoto_itStartsAgain_andLeavingForgetsThePhoto() {
        val kept = SavedStateHandle()
        val before = viewModel(kept) { emptyList() }
        before.onPhotoPicked(uriOf(Bitmap.createBitmap(30, 40, Bitmap.Config.ARGB_8888)))
        waitUntil("the problem") { before.state.step == CreateStep.PROBLEM }
        val copies = File(app.cacheDir, "create")
        assertEquals(1, copies.list()!!.size)
        copies.deleteRecursively()

        val after = viewModel(kept) { emptyList() }
        waitUntil("the start") { after.state.step == CreateStep.CHOOSE }
        assertNull(after.state.problem)

        after.onPhotoPicked(uriOf(Bitmap.createBitmap(30, 40, Bitmap.Config.ARGB_8888)))
        waitUntil("the problem") { after.state.step == CreateStep.PROBLEM }
        after.reset()
        assertEquals(0, copies.list()!!.size)
    }
}
