package com.poseit.app.ui.gallery

import android.net.Uri
import com.poseit.app.data.SavedPhoto
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

/** Days, their labels and the corners of a day's block of photos. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rGB")
class GalleryLayoutTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int): Long =
        Calendar.getInstance().apply { clear(); set(year, month - 1, day, hour, 0) }.timeInMillis

    private fun photo(id: Int, takenAt: Long) = SavedPhoto(Uri.parse("content://media/$id"), "$id.jpg", takenAt, 3, 4)

    @Test
    fun photosAreGroupedByDay() {
        val now = at(2026, 12, 23, 9)
        val photos = listOf(
            photo(5, at(2026, 12, 23, 8)),
            photo(4, at(2026, 12, 22, 23)),
            photo(3, at(2026, 12, 22, 0)),
            photo(2, at(2026, 12, 21, 12)),
            photo(1, at(2025, 12, 21, 12)),
            photo(0, 0),
        )
        val days = groupByDay(photos, now)
        assertEquals(listOf(1, 2, 1, 1, 1), days.map { it.photos.size })
        assertEquals(listOf("Today", "Yesterday"), days.take(2).map { it.label })
        // Day and month in the order and with the commas of the phone's language.
        assertEquals("Monday 21 December", days[2].label.replace(",", ""))
        assertEquals("21 December 2025", days[3].label)
        assertEquals("No date", days[4].label)
        assertEquals("two headings and two photos before it", 4, gridIndexOf(days, photos[2].uri))
        assertEquals(-1, gridIndexOf(days, Uri.parse("content://media/99")))
    }

    @Test
    fun yesterdayIsRightWhenTheClocksChange() {
        val before = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/London"))
            // 25 October 2026 had 25 hours.
            assertEquals("Yesterday", dayLabel(at(2026, 10, 25, 0), now = at(2026, 10, 26, 0)))
            // 29 March 2026 had 23.
            assertEquals("Yesterday", dayLabel(at(2026, 3, 29, 0), now = at(2026, 3, 30, 0)))
        } finally {
            TimeZone.setDefault(before)
        }
    }

    @Test
    fun aDaysBlockHasFourRoundCorners() {
        fun corners(count: Int) = (0 until count).joinToString(" ") { i ->
            with(tileCorners(i, count)) {
                buildString {
                    if (topStart) append("a")
                    if (topEnd) append("b")
                    if (bottomEnd) append("c")
                    if (bottomStart) append("d")
                    if (isEmpty()) append("-")
                }
            }
        }
        assertEquals("abcd", corners(1))
        assertEquals("ad bc", corners(2))
        assertEquals("ad - bc", corners(3))
        // A short last row leaves a step, whose outer corners are round too.
        assertEquals("a - bc cd", corners(4))
        assertEquals("a - bc d c", corners(5))
        assertEquals("a - b d - c", corners(6))
    }
}
