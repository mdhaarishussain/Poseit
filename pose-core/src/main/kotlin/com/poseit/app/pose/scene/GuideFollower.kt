package com.poseit.app.pose.scene

import com.poseit.app.pose.match.MatchGeometry
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

/**
 * Moves the guide to where [GuideFit] wants it: smoothly, not at all while the person only sways, and back to the pose's
 * own place when nobody is in view.
 *
 * Call [update] at a steady rate (about 30 times a second, more often than there are detections), so the guide glides
 * even when the detector is slow. Not thread-safe.
 */
class GuideFollower {
    var current: OverlayTransform = OverlayTransform.IDENTITY
        private set

    private var goal: OverlayTransform = OverlayTransform.IDENTITY
    private var moving = false
    private var lastMs = NEVER
    private var lastSeenMs = NEVER

    /**
     * @param target the latest [GuideFit.fit], or null while nobody is seen
     * @param frozen the person is holding the pose or a photo is about to be taken: the guide finishes its way to them and
     *   then stays, unless they walk off
     * @return the guide's new place, the same object while it doesn't move
     */
    fun update(target: OverlayTransform?, nowMillis: Long, frozen: Boolean = false): OverlayTransform {
        val dt = if (lastMs == NEVER) 0L else (nowMillis - lastMs).coerceIn(0L, MAX_STEP_MS)
        lastMs = nowMillis
        if (target != null) lastSeenMs = nowMillis
        if (frozen && !moving && (target == null || distance(target, current) <= FROZEN_ZONE)) return current

        val gone = target == null && (lastSeenMs == NEVER || nowMillis - lastSeenMs > GONE_MS)
        val wanted = target ?: if (gone) OverlayTransform.IDENTITY else goal
        if (!moving && distance(wanted, goal) > DEAD_ZONE) moving = true
        if (moving) goal = wanted
        if (current == goal) {
            moving = false
            return current
        }
        if (distance(current, goal) < ARRIVED) {
            // Close enough to stop: the next small change has to leave the dead zone again.
            if (distance(wanted, goal) < ARRIVED) moving = false
            current = goal
            return current
        }
        val k = 1f - exp(-dt / (if (gone) HOME_MS else FOLLOW_MS))
        current = OverlayTransform(
            offsetX = MatchGeometry.lerp(current.offsetX, goal.offsetX, k),
            offsetY = MatchGeometry.lerp(current.offsetY, goal.offsetY, k),
            scale = exp(MatchGeometry.lerp(ln(current.scale), ln(goal.scale), k)),
            rotation = MatchGeometry.lerp(current.rotation, goal.rotation, k),
        )
        return current
    }

    /** Starts again from [from], e.g. after the user moved the guide or picked another pose. */
    fun reset(from: OverlayTransform = OverlayTransform.IDENTITY) {
        current = from
        goal = from
        moving = false
        lastMs = NEVER
        lastSeenMs = NEVER
    }

    /** Biggest change as a fraction of the scene. */
    private fun distance(a: OverlayTransform, b: OverlayTransform): Float = maxOf(
        abs(a.offsetX - b.offsetX),
        abs(a.offsetY - b.offsetY),
        // At the edge of the figure a change of scale moves the line by about half of it.
        abs(ln(a.scale / b.scale)) * 0.5f,
        abs(a.rotation - b.rotation) / 180f,
    )

    private companion object {
        const val NEVER = Long.MIN_VALUE

        /** Time constants: the guide has caught up after about three of them. */
        const val FOLLOW_MS = 120f
        const val HOME_MS = 250f
        const val GONE_MS = 800L
        const val MAX_STEP_MS = 200L

        const val DEAD_ZONE = 0.018f

        /** The dead zone while frozen. */
        const val FROZEN_ZONE = 0.08f
        const val ARRIVED = 0.003f
    }
}
