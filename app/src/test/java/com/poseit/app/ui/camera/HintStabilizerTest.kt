package com.poseit.app.ui.camera

import com.poseit.app.pose.BodyPart
import com.poseit.app.pose.match.CoachHint
import com.poseit.app.pose.match.HintKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HintStabilizerTest {

    private val raiseArm = CoachHint("Raise your left arm", HintKind.POSE, 0.6f)
    private val stepLeft = CoachHint("Step left", HintKind.FRAMING, 0.5f)
    private val perfect = CoachHint("Perfect!", HintKind.PERFECT, 0f)
    private val nobody = CoachHint("Step into the frame", HintKind.NO_PERSON, 1f)

    @Test
    fun `hint is shown only after being top for 400 ms`() {
        val s = HintStabilizer()
        assertNull(s.update(raiseArm, 0))
        assertNull(s.update(raiseArm, 399))
        assertEquals(raiseArm, s.update(raiseArm, 400))
    }

    @Test
    fun `flickering hints never reach the screen`() {
        val s = HintStabilizer()
        for (t in 0L..2000L step 100L) {
            val shown = s.update(if ((t / 100) % 2 == 0L) raiseArm else stepLeft, t)
            assertNull("t=$t", shown)
        }
    }

    @Test
    fun `shown hint stays at least 1500 ms`() {
        val s = HintStabilizer()
        s.update(raiseArm, 0)
        s.update(raiseArm, 400) // shown at 400
        s.update(stepLeft, 500)
        assertEquals(raiseArm, s.update(stepLeft, 1000)) // stable for 500 ms, but raiseArm shown only 600 ms
        assertEquals(raiseArm, s.update(stepLeft, 1899))
        assertEquals(stepLeft, s.update(stepLeft, 1900))
    }

    @Test
    fun `perfect and no-person replace a hint early`() {
        val s = HintStabilizer()
        s.update(raiseArm, 0)
        s.update(raiseArm, 400)
        s.update(perfect, 500)
        assertEquals(perfect, s.update(perfect, 900))

        // Leaving PERFECT is prompt too.
        s.update(nobody, 1000)
        assertEquals(nobody, s.update(nobody, 1400))
    }

    @Test
    fun `same hint with new severity keeps its timers and refreshes content`() {
        val s = HintStabilizer()
        s.update(raiseArm, 0)
        s.update(raiseArm, 400)
        val milder = raiseArm.copy(severity = 0.2f)
        assertEquals(milder, s.update(milder, 450))
        s.update(stepLeft, 1000)
        // raiseArm was shown at 400 (not re-shown at 450), so it may be replaced at 1900.
        assertEquals(stepLeft, s.update(stepLeft, 1900))
    }

    @Test
    fun `no hint clears the banner after the minimum times`() {
        val s = HintStabilizer()
        s.update(raiseArm, 0)
        s.update(raiseArm, 400)
        s.update(null, 1000)
        assertEquals(raiseArm, s.update(null, 1500))
        assertNull(s.update(null, 1900))
    }

    private fun HintStabilizer.feed(hints: List<CoachHint>, from: Long, to: Long): CoachHint? {
        var shown: CoachHint? = null
        for (t in from..to step 50L) shown = update(hints, t)
        return shown
    }

    private val bendElbow = CoachHint("Bend your left elbow more", HintKind.POSE, 0.5f)
    private val stepBack = CoachHint("Step back", HintKind.VISIBILITY, 0.93f)

    @Test
    fun `one correction is finished before the next one comes`() {
        val s = HintStabilizer()
        assertEquals(raiseArm, s.feed(listOf(raiseArm, bendElbow), 0, 2000))
        // Halfway there, the elbow has become a little more wrong than the arm.
        val milder = raiseArm.copy(severity = 0.4f)
        assertEquals(milder, s.feed(listOf(bendElbow, milder), 2050, 5000))
        // Once the arm is fine its hint is gone, and the next one comes.
        assertEquals(bendElbow, s.feed(listOf(bendElbow), 5050, 6000))
        // Something much more important doesn't wait.
        assertEquals(stepBack, s.feed(listOf(stepBack, bendElbow), 7600, 8100))
    }

    @Test
    fun `the words for one limb do not flip`() {
        val s = HintStabilizer()
        val hand = CoachHint("Raise your left hand", HintKind.POSE, 0.6f, BodyPart.LEFT_ARM)
        val elbow = CoachHint("Bend your left elbow more", HintKind.POSE, 0.6f, BodyPart.LEFT_ARM)
        assertEquals(hand, s.feed(listOf(hand), 0, 500))
        assertEquals(hand, s.feed(listOf(elbow), 550, 4000))
        assertEquals(elbow, s.feed(listOf(elbow), 4050, 5500))
        // Another limb doesn't have to wait that long.
        val foot = CoachHint("Move your left foot out", HintKind.POSE, 0.6f, BodyPart.LEFT_LEG)
        assertEquals(foot, s.feed(listOf(foot), 5550, 6800))
    }

    @Test
    fun `a hint nobody can follow makes room for another one`() {
        val s = HintStabilizer()
        val hints = listOf(stepBack, bendElbow)
        assertEquals(stepBack, s.feed(hints, 0, 9000))
        assertEquals(bendElbow, s.feed(hints, 9050, 10_500))
        assertEquals(bendElbow, s.feed(hints, 10_550, 14_000))
        // And has its turn again after a rest.
        assertEquals(stepBack, s.feed(hints, 14_050, 16_000))
        // With nothing else to say it simply stays.
        val alone = HintStabilizer()
        assertEquals(stepBack, alone.feed(listOf(stepBack), 0, 60_000))
    }

    @Test
    fun `no hints at all clears the banner`() {
        val s = HintStabilizer()
        s.feed(listOf(raiseArm), 0, 2000)
        assertNull(s.feed(emptyList(), 2050, 2500))
    }

    @Test
    fun `reset forgets everything`() {
        val s = HintStabilizer()
        s.update(raiseArm, 0)
        s.update(raiseArm, 400)
        s.reset()
        assertNull(s.displayed)
        assertNull(s.update(stepLeft, 500))
        assertEquals(stepLeft, s.update(stepLeft, 900))
    }
}
