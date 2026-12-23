package com.poseit.app.detect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InnerLinesTest {

    private val width = 160
    private val height = 220
    private val shirt = 0xFFD06040.toInt()
    private val skin = 0xFFE8B898.toInt()

    /** A body with a bare forearm across it. */
    private fun picture(arm: Int = skin) = IntArray(width * height) { i ->
        val x = i % width
        val y = i / width
        when {
            x !in 30 until 130 || y !in 20 until 200 -> 0
            y in 100 until 122 && x in 50 until 110 -> arm
            else -> shirt
        }
    }

    private fun find(p: IntArray, vararg blanks: InnerLines.Blank) =
        InnerLines.find(p, BooleanArray(p.size) { p[it] != 0 }, width, height, blanks.toList())

    @Test
    fun anArmInFrontOfTheBodyGetsALine() {
        val lines = find(picture())
        fun near(x: Int, y: Int) = (-2..2).any { dy -> lines[(y + dy) * width + x] }
        assertTrue("upper edge", (60 until 100).all { near(it, 100) })
        assertTrue("lower edge", (60 until 100).all { near(it, 122) })
        assertFalse("nothing in the middle of the arm", (60 until 100).any { lines[111 * width + it] })
        // The silhouette has its own line.
        assertFalse((20 until 200).any { y -> (30..36).any { lines[y * width + it] } })
        assertTrue("thin", lines.count { it } < 300)
    }

    @Test
    fun plainClothesAndSmallMarksStayEmpty() {
        assertEquals(0, find(picture(arm = shirt)).count { it })
        val button = picture(arm = shirt).also { p -> for (y in 60 until 66) for (x in 78 until 84) p[y * width + x] = skin }
        assertEquals(0, find(button).count { it })
    }

    @Test
    fun faintEdgesNeedAClearOneToContinue() {
        // Hardly different from the shirt: on its own that is a crease.
        assertEquals(0, find(picture(arm = 0xFFD86A4A.toInt())).count { it })
    }

    @Test
    fun facesStayBlank() {
        val lines = find(picture(), InnerLines.Blank(80f, 111f, 25f))
        for (y in 90 until 135) for (x in 60 until 100) {
            if ((x - 80) * (x - 80) + (y - 111) * (y - 111) < 24 * 24) assertFalse(lines[y * width + x])
        }
        assertTrue(lines.any { it })
    }

    @Test
    fun innerLinesAreThinnerThanTheOutline() {
        val p = picture()
        val mask = BooleanArray(p.size) { p[it] != 0 }
        val px = GuideRenderer.render(mask, width, height, GuideRenderer.CAMERA, find(p))!!
        fun alpha(x: Int, y: Int) = px[y * width + x] ushr 24
        assertTrue((97..103).any { alpha(80, it) > 180 })
        assertEquals("inside the arm nothing changes", 13, alpha(80, 111))
        assertEquals("nor outside the body", 0, alpha(5, 5))
    }
}
