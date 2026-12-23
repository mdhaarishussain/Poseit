package com.poseit.app.pose.coach

/**
 * How often the pose detector answers on this phone, and with that how long an answer stays true. A fixed limit fits no
 * phone: a fast one would coach somebody who has left, and on a very slow one every answer would be out of date before the
 * next one comes, so that no pose could ever be held.
 *
 * Not thread-safe.
 */
class AnswerPace {
    private val intervals = LongArray(9)
    private var count = 0
    private var last = NONE

    /** Two and a half times the usual time between two answers, within reason. */
    var staleAfterMillis: Long = START_MS
        private set

    fun onAnswer(nowMillis: Long) {
        val interval = nowMillis - last
        val known = last != NONE
        last = nowMillis
        if (!known || interval !in 1..BREAK_MS) return
        intervals[count++ % intervals.size] = interval
        val seen = intervals.copyOf(minOf(count, intervals.size)).apply { sort() }
        staleAfterMillis = (seen[seen.size / 2] * 5 / 2).coerceIn(SHORTEST_MS, LONGEST_MS)
    }

    /** The camera was away: the time until the next answer says nothing. */
    fun pause() {
        last = NONE
    }

    private companion object {
        const val NONE = Long.MIN_VALUE
        const val START_MS = 1_000L
        const val SHORTEST_MS = 600L
        const val LONGEST_MS = 2_500L
        const val BREAK_MS = 5_000L
    }
}
