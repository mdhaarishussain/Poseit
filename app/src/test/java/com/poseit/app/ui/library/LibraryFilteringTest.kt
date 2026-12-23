package com.poseit.app.ui.library

import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.PoseTag
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.library.BuiltInPoses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class LibraryFilteringTest {

    private fun pose(
        id: String,
        name: String = id,
        category: PoseCategory = PoseCategory.STANDING,
        people: Int = 1,
        tags: Set<PoseTag> = emptySet(),
        source: PoseSource = PoseSource.BUILT_IN,
        description: String = "",
        wide: Boolean = false,
        difficulty: Int = 1,
    ) = PoseTemplate(
        id = id,
        name = name,
        category = category,
        figures = List(people) { Skeleton(emptyMap()) },
        frameAspect = if (wide) 4f / 3f else 3f / 4f,
        description = description,
        tags = tags,
        difficulty = difficulty,
        source = source,
    )

    private val wall = pose("wall", "Cool wall lean", PoseCategory.LEANING, tags = setOf(PoseTag.WALL, PoseTag.COOL))
    private val cafe = pose("cafe", "Coffee time", PoseCategory.SITTING, tags = setOf(PoseTag.CAFE), description = "Sit back and smile")
    private val couple = pose("couple", "Hand in hand", PoseCategory.COUPLE, people = 2, tags = setOf(PoseTag.BEACH, PoseTag.ROMANTIC))
    private val group = pose("group", "Row of friends", PoseCategory.GROUP, people = 4, tags = setOf(PoseTag.BEACH, PoseTag.PLAYFUL))
    private val mine = pose("mine", "My beach pose", PoseCategory.CUSTOM, source = PoseSource.FROM_PHOTO)
    private val all = listOf(mine, wall, cafe, couple, group)

    private fun ids(filter: LibraryFilter) = LibraryFiltering.results(all, filter).map { it.id }

    @Test
    fun `search needs every word and ignores case and accents`() {
        assertEquals(listOf("wall"), ids(LibraryFilter(query = "WALL lean")))
        assertEquals(emptyList<String>(), ids(LibraryFilter(query = "wall coffee")))
        assertEquals(listOf("cafe"), ids(LibraryFilter(query = " Café,  restaurant")))
        assertEquals(listOf("cafe"), ids(LibraryFilter(query = "smile")))
        assertEquals(listOf("couple"), ids(LibraryFilter(query = "couple")))
        assertEquals(listOf("group"), ids(LibraryFilter(query = "friends")))
    }

    @Test
    fun `a match in the name comes before one in the description`() {
        val byText = pose("text", "Doorway", description = "Like a lean")
        val byName = pose("name", "Shoulder lean")
        assertEquals(listOf("name", "text"), LibraryFiltering.results(listOf(byText, byName), LibraryFilter(query = "lean")).map { it.id })
    }

    @Test
    fun `a search finds every pose, whatever category or filters are on`() {
        val sitting = LibraryFilter(query = "wall", category = PoseCategory.SITTING, people = PeopleFilter.TWO, place = PoseTag.CAFE, mood = PoseTag.ROMANTIC)
        assertEquals(listOf("wall"), ids(sitting))
        assertEquals("only spaces are no search", listOf("cafe"), ids(LibraryFilter(query = "  ", category = PoseCategory.SITTING)))
    }

    @Test
    fun `filters combine`() {
        assertEquals(listOf("couple", "group"), ids(LibraryFilter(place = PoseTag.BEACH)))
        assertEquals(listOf("group"), ids(LibraryFilter(place = PoseTag.BEACH, people = PeopleFilter.GROUP)))
        assertEquals(listOf("couple"), ids(LibraryFilter(mood = PoseTag.ROMANTIC, category = PoseCategory.COUPLE)))
        assertEquals(emptyList<String>(), ids(LibraryFilter(people = PeopleFilter.ME, category = PoseCategory.COUPLE)))
        assertEquals(listOf("mine", "wall", "cafe"), ids(LibraryFilter(people = PeopleFilter.ME)))
    }

    @Test
    fun `a category alone is browsing, a search or filter shows results`() {
        assertFalse(LibraryFilter(category = PoseCategory.FUN).showsResults)
        assertFalse(LibraryFilter(query = "  ").showsResults)
        assertTrue(LibraryFilter(query = "a").showsResults)
        val filter = LibraryFilter(people = PeopleFilter.TWO, mood = PoseTag.COOL, category = PoseCategory.FUN)
        assertTrue(filter.showsResults)
        assertEquals(2, filter.sheetCount)
    }

    @Test
    fun `unfiltered, your own poses lead and the categories take turns`() {
        val library = LibraryFiltering.mixed(BuiltInPoses.all + mine)
        assertEquals("mine", library.first().id)
        assertEquals(BuiltInPoses.all.size + 1, library.distinctBy { it.id }.size)
        val firstRound = library.drop(1).take(11)
        assertEquals("one of each", 11, firstRound.map { it.category }.distinct().size)
        // One category keeps the order the library has.
        val standing = LibraryFiltering.results(BuiltInPoses.all, LibraryFilter(category = PoseCategory.STANDING))
        assertEquals(BuiltInPoses.byCategory(PoseCategory.STANDING), standing)
    }

    @Test
    fun `wide poses never leave a hole in the grid`() {
        val a = pose("a"); val b = pose("b"); val c = pose("c")
        val w = pose("w", wide = true); val x = pose("x", wide = true)
        fun rows(vararg poses: PoseTemplate, columns: Int = 2) = LibraryFiltering.inRows(poses.toList(), columns).joinToString("") { it.id }
        assertEquals("wab", rows(w, a, b))
        assertEquals("abw", rows(a, w, b))
        assertEquals("abwxc", rows(a, w, x, b, c))
        assertEquals("aw", rows(a, w))
        assertEquals("awb", rows(a, w, b, columns = 3))
        assertEquals("abcw", rows(a, b, w, c, columns = 3))

        for (columns in 2..4) {
            val ordered = LibraryFiltering.inRows(LibraryFiltering.mixed(BuiltInPoses.all), columns)
            assertEquals(BuiltInPoses.all.size, ordered.distinctBy { it.id }.size)
            var column = 0
            for (pose in ordered) {
                val span = if (pose.isWide) 2 else 1
                assertTrue("${pose.id} fits its row of $columns", column + span <= columns)
                column = (column + span) % columns
            }
        }
    }

    @Test
    fun `today's poses stay the same all day and change the next`() {
        val today = LibraryFiltering.forToday(BuiltInPoses.all + mine, 20_000, firstTime = false)
        assertEquals(today, LibraryFiltering.forToday(BuiltInPoses.all + mine, 20_000, firstTime = false))
        assertNotEquals(today, LibraryFiltering.forToday(BuiltInPoses.all + mine, 20_001, firstTime = false))
        for (day in 20_000L..20_060L) {
            val poses = LibraryFiltering.forToday(BuiltInPoses.all + mine, day, firstTime = false)
            assertEquals(6, poses.distinctBy { it.id }.size)
            assertEquals("different kinds of pose", 6, poses.map { it.category }.distinct().size)
            assertTrue("upright and built in", poses.none { it.isWide || it.isCustom })
            assertTrue("clear pictures", poses.none { it.id in setOf("floor_overhead_lie", "couple_cheek_kiss", "couple_side_hug", "port_collar_adjust") })
            assertEquals("easy ones first", poses.map { it.difficulty }.sorted(), poses.map { it.difficulty })
        }
    }

    @Test
    fun `the first time, today's poses are easy ones for one person`() {
        for (day in 20_000L..20_060L) {
            val poses = LibraryFiltering.forToday(BuiltInPoses.all, day, firstTime = true)
            assertEquals(6, poses.size)
            assertTrue(poses.all { it.difficulty == 1 && it.personCount == 1 })
        }
        assertEquals(emptyList<PoseTemplate>(), LibraryFiltering.forToday(listOf(mine), 20_000, firstTime = true))
    }

    @Test
    fun `similar poses are of the same kind and never the pose itself`() {
        for (pose in BuiltInPoses.all) {
            val similar = LibraryFiltering.similar(pose, BuiltInPoses.all)
            assertEquals(8, similar.size)
            assertTrue(similar.none { it.id == pose.id })
            assertEquals("the closest one to ${pose.id}", pose.category, similar.first().category)
        }
        // A pose of your own has no category in common with any, but the number of people still counts.
        val drawnCouple = pose("own", category = PoseCategory.CUSTOM, people = 2, source = PoseSource.DRAWN)
        assertTrue(LibraryFiltering.similar(drawnCouple, BuiltInPoses.all).all { it.personCount == 2 })
    }

    /** Flipping a pose swaps left and right, so a tip that names a side would become wrong. */
    @Test
    fun `no tip names a side`() {
        val side = Regex("""\b(left|right)\b""", RegexOption.IGNORE_CASE)
        for (pose in BuiltInPoses.all) for (tip in pose.tips) assertFalse("${pose.id}: $tip", side.containsMatchIn(tip))
    }

    @Test
    fun `days change at midnight where the user is`() {
        val utc = TimeZone.getTimeZone("UTC")
        val kolkata = TimeZone.getTimeZone("Asia/Kolkata")
        val lateEvening = 19L * 3_600_000 // 19:00 UTC on 1 January 1970, 00:30 the next day in Kolkata
        assertEquals(0L, LibraryFiltering.localEpochDay(lateEvening, utc))
        assertEquals(1L, LibraryFiltering.localEpochDay(lateEvening, kolkata))
        assertEquals(-1L, LibraryFiltering.localEpochDay(-1L, utc))
    }

    @Test
    fun `only categories, places and moods with poses are offered`() {
        assertEquals(
            listOf(PoseCategory.SITTING, PoseCategory.LEANING, PoseCategory.COUPLE, PoseCategory.GROUP, PoseCategory.CUSTOM),
            LibraryFiltering.categories(all),
        )
        val (places, moods) = LibraryFiltering.placesAndMoods(all)
        assertEquals(listOf(PoseTag.BEACH, PoseTag.CAFE, PoseTag.WALL), places)
        assertEquals(listOf(PoseTag.PLAYFUL, PoseTag.COOL, PoseTag.ROMANTIC), moods)
    }
}
