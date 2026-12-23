package com.poseit.app.ui.create

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.poseit.app.PoseitApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Cutting the found people out of a photo, and telling which of them a tap means. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PhotoPeopleTest {

    private val app: PoseitApp get() = ApplicationProvider.getApplicationContext()
    private val couple = PhotoPeopleFixture.people(PhotoPeopleFixture.COUPLE)

    private fun Bitmap.alpha(x: Float, y: Float) = getPixel((x * width).toInt(), (y * height).toInt()) ushr 24

    @Test
    fun cutout_keepsThePeopleAndNothingElse() {
        val photo = PhotoPeopleFixture.photo(app, PhotoPeopleFixture.COUPLE)
        val both = PhotoPeople.cutout(photo, couple)!!
        assertEquals("the sky", 0, both.alpha(0.5f, 0.05f))
        assertEquals("her back", 255, both.alpha(0.27f, 0.6f))
        assertEquals("his back", 255, both.alpha(0.75f, 0.6f))
        assertEquals("his shirt keeps its colour", photo.getPixel(506, 540), both.getPixel(both.width * 3 / 4, both.height * 3 / 5))

        val him = PhotoPeople.cutout(photo, couple.drop(1))!!
        assertEquals(0, him.alpha(0.27f, 0.6f))
        assertEquals(255, him.alpha(0.75f, 0.6f))
    }

    @Test
    fun withoutMasks_thereIsNothingToCutOut() {
        val photo = PhotoPeopleFixture.photo(app, PhotoPeopleFixture.COUPLE)
        assertNull(PhotoPeople.cutout(photo, couple.map { PhotoPerson(it.skeleton, null) }))
        assertNull(PhotoPeople.outline(couple.map { PhotoPerson(it.skeleton, null) }))
        assertNotNull(PhotoPeople.outline(couple))
    }

    @Test
    fun taps_findThePersonUnderTheFinger() {
        assertEquals(0, personAt(couple, 0.27f, 0.6f))
        assertEquals(1, personAt(couple, 0.75f, 0.6f))
        assertNull(personAt(couple, 0.5f, 0.02f))
        // Without masks the box around the joints has to do.
        val jointsOnly = couple.map { PhotoPerson(it.skeleton, null) }
        assertEquals(0, personAt(jointsOnly, 0.27f, 0.6f))
        assertEquals(1, personAt(jointsOnly, 0.78f, 0.6f))
    }

    @Test
    fun notes_sayWhatThePhotoCutsOff() {
        fun note(people: List<PhotoPerson>) = missingPart(CreateUiState(people = people, selected = people.indices.toSet()))
        assertNull(note(PhotoPeopleFixture.people(PhotoPeopleFixture.WALKING)))
        assertTrue(note(couple).orEmpty().contains("photo"))
    }
}
