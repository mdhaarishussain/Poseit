package com.poseit.app.ui.camera

import com.poseit.app.pose.Joint
import com.poseit.app.pose.Skeleton

/**
 * Notices that the one person who is followed is probably not the one who poses. The detector stays with whoever it found
 * first, so somebody passing far behind could keep the guide while the right person stands in the middle. Letting it look
 * for two all the time takes twice as long for every frame (measured: 25 instead of 13 ms), so it is asked to look afresh
 * only when the person it has is small or at the edge of the picture. It then takes the one who is seen best.
 *
 * Not thread-safe.
 */
internal class WrongPersonWatch {
    private var doubtfulSince = NEVER
    private var lookedAt = NEVER

    fun shouldLookAgain(person: Skeleton?, sceneAspect: Float, nowMillis: Long): Boolean {
        if (person == null || !person.isDoubtful(sceneAspect)) {
            doubtfulSince = NEVER
            return false
        }
        if (doubtfulSince == NEVER) doubtfulSince = nowMillis
        if (nowMillis - doubtfulSince < SURE_MS || lookedAt != NEVER && nowMillis - lookedAt < AGAIN_MS) return false
        lookedAt = nowMillis
        return true
    }

    private fun Skeleton.isDoubtful(aspect: Float): Boolean {
        val middle = TORSO.mapNotNull(::get).takeIf { it.isNotEmpty() }?.let { torso -> torso.sumOf { it.x.toDouble() } / torso.size } ?: return true
        return middle !in EDGE..1 - EDGE || estimatedUnit(aspect) < SMALL
    }

    private companion object {
        const val NEVER = Long.MIN_VALUE
        const val SURE_MS = 800L
        const val AGAIN_MS = 3_000L
        const val EDGE = 0.12

        /** Torso length in picture heights: somebody who is a third as tall as the picture. */
        const val SMALL = 0.11f
        val TORSO = listOf(Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER, Joint.LEFT_HIP, Joint.RIGHT_HIP)
    }
}
