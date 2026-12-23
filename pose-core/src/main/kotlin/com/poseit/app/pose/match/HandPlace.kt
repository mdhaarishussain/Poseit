package com.poseit.app.pose.match

import com.poseit.app.pose.Joint
import com.poseit.app.pose.Vec2
import kotlin.math.abs

/**
 * Where a hand is, in the words that tell somebody where to put theirs. A direction ("Raise your left hand") leaves open how
 * far, and for a hand on the hip people lift it over their head.
 */
internal enum class HandPlace(private val words: String, private val limb: String = "hand") {
    HEAD("on your head"),
    BEHIND_HEAD("behind your head"),
    FACE("to your face"),
    OVERHEAD("above your head"),
    COLLAR("to your collar"),
    SAME_SHOULDER("to your shoulder"),
    OTHER_SHOULDER("to your %s shoulder"),
    OTHER_ELBOW("to your %s elbow"),
    CHEST("to your chest"),
    WAIST("to your waist"),
    POCKET("in your pocket"),
    THIGH("on your thigh"),
    KNEE("on your knee"),
    DOWN("down", "arm"),
    AROUND("around them", "arm"),
    IN_FRONT("in front of you"),
    BEHIND("behind you"),
    HIGH("up and out", "arm"),
    HEAD_HIGH("out at head height"),
    SIDE("out to the side", "arm"),
    WAIST_HIGH("out at waist height"),
    LOW("out a little", "arm"),
    CROSSED("Cross your arms"),
    TOGETHER("Hold hands");

    /** In the air a hand has nothing to rest on, so these say less than how to bend the arm. */
    val inTheAir: Boolean get() = this in setOf(HIGH, HEAD_HIGH, SIDE, WAIST_HIGH, LOW, IN_FRONT, BEHIND)

    fun instruction(left: Boolean): String = when (this) {
        CROSSED, TOGETHER -> words
        else -> "${Phrasing.side(left).replaceFirstChar(Char::uppercaseChar)} $limb ${words.format(Phrasing.side(!left))}"
    }
}

/**
 * Finds the [HandPlace] of a body's hands. All positions are in torso lengths.
 * @param at a joint of this body
 * @param profile [TemplateInfo.profile] of the pose
 * @param others the other people of the same picture
 */
internal class HandPlaces(
    private val at: (Joint) -> Vec2?,
    private val profile: Int,
    private val others: List<(Joint) -> Vec2?> = emptyList(),
) {
    private val neck = middle(at, Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER)
    private val hips = middle(at, Joint.LEFT_HIP, Joint.RIGHT_HIP)

    /** From the shoulders to the hips, also of somebody who leans or lies. */
    private val spine = if (neck != null && hips != null) (hips - neck).normalized() else Vec2(0f, 1f)

    private val knees = listOfNotNull(at(Joint.LEFT_KNEE), at(Joint.RIGHT_KNEE))
    private val sits: Boolean = hips != null && knees.isNotEmpty() && knees.maxOf { it.y } - hips.y < SITTING

    /** Image direction (+1 right, -1 left) that is "in front" of this body, 0 when it faces the camera. */
    private val front: Int = when {
        profile != 0 || !sits || hips == null -> profile
        else -> (knees.sumOf { (it.x - hips.x).toDouble() } / knees.size).let { if (it > 0.5) 1 else if (it < -0.5) -1 else 0 }
    }

    fun of(left: Boolean): HandPlace? {
        val arm = arm(left) ?: return null
        if (neck == null) return null
        if (crossed(neck)) return HandPlace.CROSSED
        if (others.any { it.standsBehindOrBefore() && around(arm, it) }) return HandPlace.AROUND
        return onHead(arm) ?: onLegs(arm, neck) ?: onBody(arm, neck)
            ?: HandPlace.AROUND.takeIf { others.any { around(arm, it) } }
            ?: HandPlace.TOGETHER.takeIf { others.any { together(arm, it) } }
            ?: inTheAir(arm)
    }

    private class Arm(val left: Boolean, val shoulder: Vec2, val elbow: Vec2, val wrist: Vec2, val palm: Vec2)

    private fun arm(left: Boolean): Arm? {
        val wrist = at(if (left) Joint.LEFT_WRIST else Joint.RIGHT_WRIST) ?: return null
        return Arm(
            left,
            shoulder = at(if (left) Joint.LEFT_SHOULDER else Joint.RIGHT_SHOULDER) ?: return null,
            elbow = at(if (left) Joint.LEFT_ELBOW else Joint.RIGHT_ELBOW) ?: return null,
            wrist = wrist,
            palm = at(if (left) Joint.LEFT_HAND else Joint.RIGHT_HAND)?.let { Vec2.mid(wrist, it) } ?: wrist,
        )
    }

    private fun onHead(arm: Arm): HandPlace? {
        val nose = at(Joint.NOSE) ?: return null
        val offset = arm.palm - nose
        val elbowUp = arm.elbow.y < arm.shoulder.y - 0.25f
        return when {
            offset.length < 0.48f && offset.y < -0.15f -> HandPlace.HEAD
            elbowUp && offset.length < 0.6f && abs(offset.y) < 0.3f && abs(offset.x) > 0.2f -> HandPlace.BEHIND_HEAD
            offset.length < 0.48f && neck != null && (arm.palm - neck).dot(spine) < -0.05f -> HandPlace.FACE
            offset.y < -0.35f && abs(offset.x) < 0.4f -> HandPlace.OVERHEAD
            else -> null
        }
    }

    private fun onLegs(arm: Arm, neck: Vec2): HandPlace? {
        val hangs = !sits && arm.palm.y - arm.shoulder.y > 0.9f && abs(arm.palm.x - arm.shoulder.x) < 0.45f
        val knee = knees.minOfOrNull(arm.palm::distanceTo) ?: 1f
        if (knee < 0.2f || knee < 0.45f && !hangs) return HandPlace.KNEE
        val elbowOut = (arm.elbow.x - arm.shoulder.x) * (if (arm.shoulder.x > neck.x) 1f else -1f) > 0.09f
        return when {
            sits && onThigh(arm) -> HandPlace.THIGH
            hangs && front == 0 && elbowOut && hips != null && abs(arm.palm.x - hips.x) < 0.32f && (arm.palm - neck).dot(spine) > 0.93f -> HandPlace.POCKET
            hangs -> HandPlace.DOWN
            else -> null
        }
    }

    private fun onThigh(arm: Arm): Boolean =
        listOf(Joint.LEFT_HIP to Joint.LEFT_KNEE, Joint.RIGHT_HIP to Joint.RIGHT_KNEE).any { (from, to) ->
            val hip = at(from)
            val knee = at(to)
            hip != null && knee != null && arm.palm.distanceToLine(hip, knee) < 0.3f && arm.palm.distanceTo(hip) > 0.3f
        }

    private fun onBody(arm: Arm, neck: Vec2): HandPlace? {
        val offset = arm.palm - neck
        val along = offset.dot(spine)
        val across = abs(offset.x * -spine.y + offset.y * spine.x)
        val other = at(if (arm.left) Joint.RIGHT_SHOULDER else Joint.LEFT_SHOULDER)
        val otherElbow = at(if (arm.left) Joint.RIGHT_ELBOW else Joint.LEFT_ELBOW)
        return when {
            along !in -0.12f..1f -> null
            along < 0.16f && front == 0 && other != null && arm.palm.distanceTo(other) < 0.2f -> HandPlace.OTHER_SHOULDER
            along < 0.16f && arm.palm.distanceTo(arm.shoulder) < 0.16f -> HandPlace.SAME_SHOULDER
            across > (if (front != 0) 0.35f else 0.45f) -> null
            otherElbow != null && front == 0 && arm.palm.distanceTo(otherElbow) < 0.16f -> HandPlace.OTHER_ELBOW
            along < 0.16f -> HandPlace.COLLAR
            along < 0.6f -> HandPlace.CHEST
            sits && along > 0.85f -> HandPlace.THIGH
            else -> HandPlace.WAIST
        }
    }

    /** Both forearms across the chest, each hand by the other elbow. */
    private fun crossed(neck: Vec2): Boolean {
        val l = arm(true) ?: return false
        val r = arm(false) ?: return false
        fun past(hand: Vec2, from: Vec2, to: Vec2) = (hand.x - (from.x + to.x) / 2f) * (to.x - from.x) > 0.02f
        return profile == 0 && l.palm.distanceTo(r.elbow) < 0.5f && r.palm.distanceTo(l.elbow) < 0.5f &&
            past(l.palm, l.shoulder, r.shoulder) && past(r.palm, r.shoulder, l.shoulder) &&
            maxOf((l.palm - neck).dot(spine), (r.palm - neck).dot(spine)) < 0.65f
    }

    private fun inTheAir(arm: Arm): HandPlace? {
        val hand = arm.palm - arm.shoulder
        return when {
            hand.y < -0.55f -> HandPlace.HIGH
            front != 0 -> if ((arm.palm.x - (hips ?: arm.shoulder).x) * front < 0f) HandPlace.BEHIND else HandPlace.IN_FRONT
            hand.y < -0.2f -> HandPlace.HEAD_HIGH
            hand.y < 0.45f -> HandPlace.SIDE
            hand.y < 0.95f -> HandPlace.WAIST_HIGH
            else -> HandPlace.LOW
        }
    }

    // ------------------------------------------------------------------ the other people

    private fun together(arm: Arm, other: (Joint) -> Vec2?): Boolean =
        listOf(Joint.LEFT_WRIST, Joint.RIGHT_WRIST).any { w -> other(w)?.let { it.distanceTo(arm.wrist) < 0.3f } == true }

    private fun around(arm: Arm, other: (Joint) -> Vec2?): Boolean {
        val from = middle(other, Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER) ?: return false
        val to = middle(other, Joint.LEFT_HIP, Joint.RIGHT_HIP) ?: return false
        return arm.palm.distanceToLine(from, to) < 0.45f
    }

    private fun ((Joint) -> Vec2?).standsBehindOrBefore(): Boolean =
        neck != null && middle(this, Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER)?.let { it.distanceTo(neck) < 0.7f } == true

    private companion object {
        /** Knees less than this below the hips. */
        const val SITTING = 0.55f

        fun middle(at: (Joint) -> Vec2?, a: Joint, b: Joint): Vec2? = at(a)?.let { p -> at(b)?.let { Vec2.mid(p, it) } }

        fun Vec2.distanceToLine(a: Vec2, b: Vec2): Float {
            val line = b - a
            val t = if (line.length < 1e-4f) 0f else ((this - a).dot(line) / line.dot(line)).coerceIn(0f, 1f)
            return distanceTo(a + line * t)
        }
    }
}
