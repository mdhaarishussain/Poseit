package com.poseit.app.ui.camera

import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.Skeleton

/**
 * Hands-free trigger: fires once when somebody keeps a hand well above their head for [holdMillis]. A hand that only
 * reaches the face or the hair is on its way to a pose.
 * After firing, the hand has to come down again before the next trigger (holding the hand up does not
 * start timer after timer).
 *
 * Not thread-safe: call from one thread (the camera pipeline).
 */
class HandRaiseDetector(
    private val holdMillis: Long = 1000L,
    private val minVisibility: Float = 0.5f,
) {
    private var raisedSince = NOT_RAISED
    private var armed = true

    /**
     * @param people detections in scene space
     * @param sceneAspect scene width / height
     * @param allowTrigger false while the trigger must not fire (e.g. a timer is already running); the
     *   detector then only watches for the hand coming down, and a new full hold is needed afterwards
     * @return true exactly once per completed hold
     */
    fun update(people: List<Skeleton>, sceneAspect: Float, nowMillis: Long, allowTrigger: Boolean = true): Boolean {
        val raised = people.any { isHandRaised(it, sceneAspect, minVisibility) }
        if (!raised) {
            raisedSince = NOT_RAISED
            armed = true
            return false
        }
        if (!allowTrigger || !armed) {
            raisedSince = NOT_RAISED
            return false
        }
        if (raisedSince == NOT_RAISED) raisedSince = nowMillis
        if (nowMillis - raisedSince >= holdMillis) {
            armed = false
            raisedSince = NOT_RAISED
            return true
        }
        return false
    }

    fun reset() {
        raisedSince = NOT_RAISED
        armed = true
    }

    companion object {
        private const val NOT_RAISED = Long.MIN_VALUE

        /** How far (torso lengths) the wrist must be above the nose: the top of the head is about 0.3 above it. */
        private const val MARGIN_UNITS = 0.45f

        /** True when a visible wrist is well above the head. */
        fun isHandRaised(person: Skeleton, aspect: Float, minVisibility: Float = 0.5f, marginUnits: Float = MARGIN_UNITS): Boolean {
            if (!person.isVisible(Joint.NOSE, minVisibility)) return false
            val nose = person[Joint.NOSE] ?: return false
            val margin = person.estimatedUnit(aspect) * marginUnits
            return listOf(Joint.LEFT_WRIST, Joint.RIGHT_WRIST).any { wrist ->
                val p = person[wrist]
                p != null && person.isVisible(wrist, minVisibility) && p.y < nose.y - margin
            }
        }

        /**
         * Template wrists up to this many body units BELOW the nose still count as raised: a person reproducing a
         * hand-at-head-height pose easily lifts it higher first and would trigger the timer.
         */
        private const val TEMPLATE_MARGIN_UNITS = -0.25f

        /** True when the pose itself has a hand above or near the head (the trigger would fire while posing). */
        fun templateRaisesHand(template: PoseTemplate): Boolean =
            template.figures.any { isHandRaised(it, template.frameAspect, minVisibility = 0f, marginUnits = TEMPLATE_MARGIN_UNITS) }
    }
}
