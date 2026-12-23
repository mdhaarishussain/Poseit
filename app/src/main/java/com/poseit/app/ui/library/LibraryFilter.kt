package com.poseit.app.ui.library

import androidx.compose.runtime.Immutable
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.PoseTag
import com.poseit.app.pose.PoseTemplate
import java.text.Normalizer
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

/** "Who's in the photo?" */
enum class PeopleFilter(val label: String) {
    ANYONE("Anyone"),
    ME("Just me"),
    TWO("Two people"),
    GROUP("A group");

    fun matches(personCount: Int): Boolean = when (this) {
        ANYONE -> true
        ME -> personCount <= 1
        TWO -> personCount == 2
        GROUP -> personCount >= 3
    }
}

/**
 * What the library is narrowed down to. One [place] and one [mood] at a time, so combining them rarely ends in "no
 * results".
 */
@Immutable
data class LibraryFilter(
    val query: String = "",
    val category: PoseCategory? = null,
    val people: PeopleFilter = PeopleFilter.ANYONE,
    val place: PoseTag? = null,
    val mood: PoseTag? = null,
) {
    /** How many of the choices behind the filter button are on. */
    val sheetCount: Int get() = listOf(people != PeopleFilter.ANYONE, place != null, mood != null).count { it }

    /** True while searching or filtering, when the screen shows results and nothing else. A category alone is browsing. */
    val showsResults: Boolean get() = query.isNotBlank() || sheetCount > 0
}

/** A user-made pose (from a photo or drawn in the editor) rather than one shipped with the app. */
val PoseTemplate.isCustom: Boolean get() = source != PoseSource.BUILT_IN

/** Wider than tall (most groups): its picture gets two columns of a grid. */
val PoseTemplate.isWide: Boolean get() = frameAspect > 1f

/** The shape of the pose's picture in a row of pictures of one height: its own, within reason for a user's photo. */
val PoseTemplate.rowAspect: Float get() = frameAspect.coerceIn(0.6f, 1.5f)

/** Which poses the library shows and in what order. No Android, so plain tests can check it. */
object LibraryFiltering {

    /**
     * The poses that match [filter]. A search looks through all of them, whatever else is chosen, and puts those whose
     * name matches first. Without a category they are [mixed]; otherwise [all]'s order stays.
     */
    fun results(all: List<PoseTemplate>, filter: LibraryFilter): List<PoseTemplate> {
        val tokens = tokenize(filter.query)
        if (tokens.isNotEmpty()) {
            return all.filter { matches(searchText(it), tokens) }.sortedByDescending { matches(normalize(it.name), tokens) }
        }
        val matches = all.filter { pose ->
            filter.people.matches(pose.personCount) &&
                (filter.category == null || pose.category == filter.category) &&
                (filter.place == null || filter.place in pose.tags) &&
                (filter.mood == null || filter.mood in pose.tags)
        }
        return if (filter.category == null) mixed(matches) else matches
    }

    /**
     * Your own poses, then one pose of each category in turn, so that the first screens show how different poses can
     * be instead of ten people standing.
     */
    fun mixed(poses: List<PoseTemplate>): List<PoseTemplate> {
        val (own, builtIn) = poses.partition { it.isCustom }
        val categories = builtIn.groupBy { it.category }.values
        val rounds = categories.maxOfOrNull { it.size } ?: 0
        return own + (0 until rounds).flatMap { round -> categories.mapNotNull { it.getOrNull(round) } }
    }

    /**
     * [poses] for a grid of [columns] where a [isWide] pose takes two of them: one that doesn't fit in the rest of its
     * row waits for the next row, so the grid has no holes.
     */
    fun inRows(poses: List<PoseTemplate>, columns: Int): List<PoseTemplate> {
        val out = ArrayList<PoseTemplate>(poses.size)
        val waiting = ArrayDeque<PoseTemplate>()
        var column = 0
        fun place(pose: PoseTemplate, span: Int) {
            out += pose
            column = (column + span) % columns
        }
        for (pose in poses) {
            if (!pose.isWide) place(pose, 1) else waiting += pose
            while (waiting.isNotEmpty() && column + 2 <= columns) place(waiting.removeFirst(), 2)
        }
        return out + waiting
    }

    /** Not for the big pictures of the day: these show less clearly than others what to do. */
    private val NOT_FOR_TODAY = setOf("floor_overhead_lie", "couple_cheek_kiss", "couple_side_hug", "port_collar_adjust")

    /**
     * Today's few poses: the same all day long, others tomorrow. Only built-in upright ones, from different categories
     * as far as possible. [firstTime] (no pose tried yet) picks easy ones for one person; the easiest come first anyway.
     */
    fun forToday(all: List<PoseTemplate>, epochDay: Long, firstTime: Boolean, count: Int = 6): List<PoseTemplate> {
        val pool = all.filter { !it.isCustom && !it.isWide && it.id !in NOT_FOR_TODAY && (!firstTime || (it.difficulty == 1 && it.personCount == 1)) }
            .shuffled(Random(epochDay))
        val (varied, more) = pool.withIndex().partition { (i, pose) -> pool.indexOfFirst { it.category == pose.category } == i }
        return (varied + more).map { it.value }.take(count).sortedBy { it.difficulty }
    }

    /** The built-in poses most like [pose]: same category, as many people, shared places and moods. */
    fun similar(pose: PoseTemplate, all: List<PoseTemplate>, count: Int = 8): List<PoseTemplate> =
        all.filter { !it.isCustom && it.id != pose.id }
            .sortedByDescending { other ->
                (if (other.category == pose.category) 20 else 0) +
                    (if (other.personCount == pose.personCount) 3 else 0) +
                    other.tags.count { it in pose.tags }
            }
            .take(count)

    /** What a search looks through: name, description, category, tags and the number of people. */
    private fun searchText(pose: PoseTemplate): String = normalize(
        buildString {
            append(pose.name).append(' ').append(pose.description).append(' ').append(pose.category.label)
            pose.tags.forEach { append(' ').append(it.label) }
            append(
                when {
                    pose.personCount <= 1 -> " solo single"
                    pose.personCount == 2 -> " couple duo pair two"
                    else -> " group friends"
                },
            )
        },
    )

    private fun matches(text: String, tokens: List<String>) = tokens.all { it in text }

    private fun tokenize(query: String): List<String> = normalize(query).split(' ', '\t', '\n', ',').filter { it.isNotBlank() }

    /** Lower case without accents, so "cafe" finds "Café & restaurant". */
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase(Locale.ROOT)

    /** Days since 1970-01-01 in [timeZone] (works on API 24 without java.time). */
    fun localEpochDay(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long =
        Math.floorDiv(nowMillis + timeZone.getOffset(nowMillis), MILLIS_PER_DAY)

    /** The categories that have poses, in the order of [PoseCategory]. */
    fun categories(all: List<PoseTemplate>): List<PoseCategory> {
        val used = all.mapTo(HashSet()) { it.category }
        return PoseCategory.entries.filter { it in used }
    }

    /** The places and the moods that at least one pose has. */
    fun placesAndMoods(all: List<PoseTemplate>): Pair<List<PoseTag>, List<PoseTag>> {
        val used = all.flatMapTo(HashSet()) { it.tags }
        return PoseTag.entries.filter { it in used }.partition { it.isLocation }
    }

    private const val MILLIS_PER_DAY = 86_400_000L
    private val DIACRITICS = Regex("\\p{Mn}+")
}
