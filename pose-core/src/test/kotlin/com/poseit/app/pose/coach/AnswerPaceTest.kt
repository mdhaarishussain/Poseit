package com.poseit.app.pose.coach

import org.junit.Assert.assertEquals
import org.junit.Test

class AnswerPaceTest {

    private fun pace(vararg intervals: Long) = AnswerPace().apply {
        var t = 1_000L
        onAnswer(t)
        intervals.forEach { t += it; onAnswer(t) }
    }.staleAfterMillis

    @Test
    fun anAnswerStaysTrueForTwoAndAHalfOfThem() {
        assertEquals("a normal phone", 600L, pace(66, 70, 66, 80, 66))
        assertEquals("a slow one", 2_000L, pace(800, 780, 820, 800))
        assertEquals("never longer than this", 2_500L, pace(1_800, 1_900, 2_000))
        assertEquals("one hiccup changes nothing", 600L, pace(66, 66, 1_900, 66, 66))
    }

    @Test
    fun aPauseIsNoAnswerTime() {
        val pace = AnswerPace()
        listOf(0L, 100L, 200L, 300L).forEach(pace::onAnswer)
        pace.pause()
        listOf(4_000L, 4_100L).forEach(pace::onAnswer)
        pace.onAnswer(60_000L)
        assertEquals(600L, pace.staleAfterMillis)
    }
}
