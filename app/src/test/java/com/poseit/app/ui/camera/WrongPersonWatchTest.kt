package com.poseit.app.ui.camera

import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.dsl.pose
import org.junit.Assert.assertEquals
import org.junit.Test

class WrongPersonWatchTest {

    private fun person(x: Float, height: Float): Skeleton =
        pose("p", "P", PoseCategory.STANDING) { figure(cx = x, bodyHeight = height) { } }.figures.single().let { Skeleton(it.points) }

    /** When it asks for another look within ten seconds, at 15 answers a second. */
    private fun looks(person: Skeleton?): List<Long> {
        val watch = WrongPersonWatch()
        return (0L..10_000L step 66).filter { watch.shouldLookAgain(person, 0.75f, it) }
    }

    @Test
    fun `whoever stands in the picture is followed`() {
        assertEquals(emptyList<Long>(), looks(person(0.5f, 0.8f)))
        assertEquals(emptyList<Long>(), looks(person(0.25f, 0.5f)))
        assertEquals("nobody: the detector looks by itself", emptyList<Long>(), looks(null))
    }

    @Test
    fun `somebody far away or at the edge is doubted now and then`() {
        for (passerBy in listOf(person(0.5f, 0.25f), person(0.03f, 0.8f))) {
            val looks = looks(passerBy)
            assertEquals("$looks", 4, looks.size)
            assertEquals(858L, looks.first())
        }
    }
}
