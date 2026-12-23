package com.poseit.app.pose.scene

import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.TestFixtures.ASPECT
import com.poseit.app.pose.TestFixtures.detected
import com.poseit.app.pose.Vec2
import com.poseit.app.pose.dsl.FigureBuilder
import com.poseit.app.pose.dsl.pose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideFitTest {

    private val armUp = pose("up", "Up", PoseCategory.STANDING) { figure(bodyHeight = 0.8f) { leftArm(100f, 170f); rightArm(-30f, 40f) } }

    private fun fit(people: List<Skeleton>, template: com.poseit.app.pose.PoseTemplate = armUp) = GuideFit.fit(template, false, people, ASPECT)

    private fun assertClose(expected: OverlayTransform, actual: OverlayTransform?, place: Float = 0.02f, size: Float = 0.07f) {
        assertNotNull(actual)
        assertEquals("x", expected.offsetX, actual!!.offsetX, place)
        assertEquals("y", expected.offsetY, actual.offsetY, place)
        assertEquals("scale", expected.scale, actual.scale, size * expected.scale)
        assertEquals("never rotates", 0f, actual.rotation, 0f)
    }

    private fun person(t: OverlayTransform, block: FigureBuilder.() -> Unit): Skeleton =
        detected(SceneMapping.templateToScene(pose("p", "P", PoseCategory.STANDING) { figure(bodyHeight = 0.8f, block = block) }, ASPECT, t).single())

    @Test
    fun liesOnAPersonInThePose() {
        for (t in listOf(OverlayTransform(), OverlayTransform(0.2f, 0.1f, 0.6f), OverlayTransform(-0.15f, -0.05f, 1.3f))) {
            assertClose(t, fit(listOf(detected(SceneMapping.templateToScene(armUp, ASPECT, t).single()))))
        }
    }

    @Test
    fun liesOnThePersonBeforeTheyAreInThePose() {
        // Both arms still hang, and one leg is somewhere else: torso and head say where the body is.
        val t = OverlayTransform(0.18f, 0.08f, 0.7f)
        val figure = SceneMapping.templateToScene(armUp, ASPECT, t).single()
        val someone = person(t) { leftLeg(80f, 10f) }
        // The two bounding boxes differ, so compare where the torso ends up instead of the raw transform.
        val fitted = SceneMapping.templateToScene(armUp, ASPECT, fit(listOf(someone))!!).single()
        val gap = Vec2((fitted.midShoulder()!!.x - someone.midShoulder()!!.x) * ASPECT, fitted.midShoulder()!!.y - someone.midShoulder()!!.y)
        assertTrue("shoulders ${gap.length / figure.unit} torso lengths apart", gap.length < 0.12f * figure.unit)
        assertEquals(1f, fitted.unit / figure.unit, 0.08f)
    }

    @Test
    fun sizesStaySensible() {
        val tiny = person(OverlayTransform(scale = 0.15f)) {}
        assertEquals(OverlayTransform.MIN_SCALE, fit(listOf(tiny))!!.scale, 0f)
        val huge = person(OverlayTransform(scale = 4f)) {}
        assertEquals(OverlayTransform.MAX_SCALE, fit(listOf(huge))!!.scale, 0f)
    }

    @Test
    fun nobodyMeansNoFit() {
        assertNull(fit(emptyList()))
        assertNull(fit(listOf(Skeleton(emptyMap()))))
        val p = person(OverlayTransform.IDENTITY) {}
        assertNull("ghost", fit(listOf(p.copy(visibility = p.points.keys.associateWith { 0.05f }))))
        assertNull("only a foot", fit(listOf(p.copy(points = p.points.filterKeys { it == Joint.LEFT_FOOT }))))
        val nan = p.mapPoints { Vec2(Float.NaN, it.y) }
        assertNull(fit(listOf(nan)))
    }

    private val couple = pose("c", "C", PoseCategory.COUPLE) {
        figure(cx = 0.3f, bodyHeight = 0.7f) { leftArm(80f, 90f) }
        figure(cx = 0.7f, bodyHeight = 0.6f) { rightArm(-80f, -90f) }
    }

    @Test
    fun aGroupKeepsItsArrangement() {
        val t = OverlayTransform(0.05f, 0.1f, 0.7f)
        val people = SceneMapping.templateToScene(couple, ASPECT, t).map { detected(it) }
        assertClose(t, fit(people, couple))
        assertClose(t, fit(people.reversed(), couple))
        // Standing a little further apart moves nobody's guide away from the middle between them.
        val spread = listOf(people[0].mapPoints { Vec2(it.x - 0.04f, it.y) }, people[1].mapPoints { Vec2(it.x + 0.04f, it.y) })
        assertClose(t, fit(spread, couple), place = 0.03f)
    }

    @Test
    fun onePersonOfACoupleGetsTheirOwnPlace() {
        // Only the smaller one on the right is in view: the guide shows the partner where to stand.
        val t = OverlayTransform(-0.05f, 0.05f, 0.8f)
        val right = detected(SceneMapping.templateToScene(couple, ASPECT, t)[1])
        assertClose(t, fit(listOf(right), couple), place = 0.03f)
    }

    // ------------------------------------------------------------------ following

    private fun GuideFollower.run(target: OverlayTransform?, from: Long, millis: Long, frozen: Boolean = false): OverlayTransform {
        var last = current
        for (t in from..from + millis step 33L) last = update(target, t, frozen)
        return last
    }

    @Test
    fun followsSmoothlyAndArrives() {
        val f = GuideFollower()
        val target = OverlayTransform(0.3f, 0.1f, 0.7f)
        f.update(target, 0)
        var previous = 0f
        for (t in 33L..330L step 33L) {
            val x = f.update(target, t).offsetX
            assertTrue("moves on at $t: $previous -> $x", x > previous && x - previous < 0.1f)
            previous = x
        }
        assertTrue("nearly there after 330 ms: $previous", previous > 0.27f)
        assertEquals(target, f.run(target, 363, 700))
    }

    @Test
    fun swayingDoesNotMoveIt() {
        val f = GuideFollower()
        val target = OverlayTransform(0.1f, 0f, 0.8f)
        f.run(target, 0, 1500)
        val resting = f.current
        for (i in 0..60) {
            val sway = OverlayTransform(0.1f + if (i % 2 == 0) 0.01f else -0.01f, 0.008f, 0.8f * if (i % 3 == 0) 1.02f else 0.985f)
            assertTrue("same object, so nothing is redrawn", f.update(sway, 1600L + i * 33) === resting)
        }
        assertEquals(0.2f, f.run(OverlayTransform(0.2f, 0f, 0.8f), 4000, 1500).offsetX, 0.004f)
    }

    @Test
    fun staysPutWhileFrozen() {
        val f = GuideFollower()
        f.run(OverlayTransform(0.1f, 0f, 0.8f), 0, 1500)
        val resting = f.current
        assertTrue(f.run(OverlayTransform(0.16f, 0.05f, 0.85f), 1600, 3000, frozen = true) === resting)
        assertTrue(f.run(null, 4633, 3000, frozen = true) === resting)
        assertEquals(0.16f, f.run(OverlayTransform(0.16f, 0.05f, 0.85f), 7700, 1500).offsetX, 0.004f)
    }

    @Test
    fun finishesItsWayBeforeItFreezes() {
        // Somebody walks in already posing: the hold starts while the guide is still coming.
        val f = GuideFollower()
        val target = OverlayTransform(0.3f, 0.1f, 0.7f)
        f.run(target, 0, 100)
        assertEquals(target, f.run(target, 133, 1200, frozen = true))
        // They take a step to the side during the countdown.
        val beside = OverlayTransform(0.1f, 0.1f, 0.7f)
        assertEquals(beside, f.run(beside, 1400, 1500, frozen = true))
    }

    @Test
    fun goesHomeWhenNobodyIsThere() {
        val f = GuideFollower()
        f.run(OverlayTransform(0.2f, 0.1f, 0.6f), 0, 1500)
        val resting = f.current
        // A detection that fails for a moment doesn't send it away.
        assertTrue(f.run(null, 1520, 600) === resting)
        val leaving = f.run(null, 2150, 400)
        assertTrue(leaving.scale > resting.scale && leaving.scale < 1f)
        assertEquals(OverlayTransform.IDENTITY, f.run(null, 2600, 3000))
    }

    @Test
    fun resetStartsFromThere() {
        val f = GuideFollower()
        f.run(OverlayTransform(0.2f, 0.1f, 0.6f), 0, 1500)
        val placed = OverlayTransform(-0.1f, 0f, 1.1f, rotation = 20f)
        f.reset(placed)
        assertEquals(placed, f.current)
        val straightened = f.run(OverlayTransform(0f, 0f, 1f), 5000, 2000)
        assertEquals(0f, straightened.rotation, 1f)
    }
}
