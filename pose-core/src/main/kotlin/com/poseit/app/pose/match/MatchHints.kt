package com.poseit.app.pose.match

import com.poseit.app.pose.BodyPart
import com.poseit.app.pose.Joint
import com.poseit.app.pose.Vec2
import com.poseit.app.pose.angleDiff
import com.poseit.app.pose.interiorAngle
import com.poseit.app.pose.limbAngle
import kotlin.math.abs
import kotlin.math.sign

/** Wording shared by every coaching message. */
internal object Phrasing {
    fun side(left: Boolean): String = if (left) "left" else "right"

    /** The subject's own side that lies toward the image right ([towardImageRight]) or the image left. */
    fun subjectSide(towardImageRight: Boolean, facing: Facing): String {
        val subjectLeftIsImageRight = facing != Facing.BACK
        return side(towardImageRight == subjectLeftIsImageRight)
    }
}

/**
 * Builds the coaching hints for one [PoseMatcher.match] call, the most useful first:
 * be in the picture, then the whole body (turn around, go lower), then the most wrong limb, the head last.
 *
 * Every hint is an instruction of at most six words that can be followed at once and is spoken aloud to the people posing,
 * whoever holds the phone. A limb that is far off is told where to go ("Left hand to your waist", see [HandPlace]), one that is
 * nearly there which way. "Left" and "right" are always the person's own. Only hints about the framing differ between a
 * person who poses alone and somebody who holds the phone for them.
 *
 * @param guideFollows the guide follows the people, so where they stand doesn't matter as long as they are in the picture
 */
internal class HintBuilder(
    private val audience: FramingAudience,
    private val templates: List<TemplateInfo>,
    mirroredView: Boolean = false,
    private val guideFollows: Boolean = false,
) {
    private val subject = audience == FramingAudience.SUBJECT

    /** What each figure is called, from left to right as shown on screen. */
    private val names: List<String> = run {
        val order = templates.indices.sortedBy { if (mirroredView) -templates[it].centre.x else templates[it].centre.x }
        val labels = when (templates.size) {
            1 -> listOf("")
            2 -> listOf("Left person: ", "Right person: ")
            3 -> listOf("Left person: ", "Middle person: ", "Right person: ")
            else -> templates.indices.map { "Person ${it + 1}: " }
        }
        templates.indices.map { labels[order.indexOf(it)] }
    }

    private fun hint(text: String, kind: HintKind, severity: Float, part: BodyPart? = null, figure: Int? = null, raisesArm: Boolean = false): CoachHint {
        val name = figure?.let { names[it] }.orEmpty()
        val full = if (name.isEmpty()) text else name + text.replaceFirstChar { it.lowercaseChar() }
        return CoachHint(full, kind, severity.coerceIn(0f, 1f), part, figure, speech = full.replace(": ", ", "), raisesArm = raisesArm)
    }

    fun noPerson(): CoachHint =
        hint(if (subject) "Step into the picture" else "Point the phone at them", HintKind.NO_PERSON, 1f)

    fun noPose(): CoachHint = hint("Pick a pose to start", HintKind.POSE, 0f)

    fun perfect(): CoachHint = hint("Hold still", HintKind.PERFECT, 0f)

    /**
     * @param assigned per template figure, its evaluation against the assigned person (null = nobody assigned)
     * @param expectedPeople how many people have to be found (fewer than figures in a tight hug)
     * @return at most [MAX_HINTS] hints, most useful first, never empty
     */
    fun build(assigned: List<PairEval?>, expectedPeople: Int = templates.size): List<CoachHint> {
        val evals = assigned.filterNotNull()
        val all = mutableListOf<CoachHint>()
        if (evals.size < expectedPeople) all += missingPeople()
        framing(evals)?.let { all += it }
        evals.forEach { all += pose(it) }
        return all.sortedByDescending { it.severity }
            .distinctBy { it.text }
            .take(MAX_HINTS)
            .ifEmpty { listOf(hint("Nearly there", HintKind.POSE, 0.05f)) }
    }

    private fun missingPeople(): CoachHint =
        hint(if (templates.size == 2) "Get both in the picture" else "Get everyone in the picture", HintKind.MISSING_PERSON, 0.97f)

    // ------------------------------------------------------------------ in the picture

    /** One framing hint for the whole picture, or null: nobody can act on two at once. */
    private fun framing(evals: List<PairEval>): CoachHint? {
        if (evals.isEmpty()) return null
        val cut = evals.flatMap { e -> e.missingJoints.mapNotNull { j -> e.detection.skeleton[j]?.let { j to it } } }
            // A hand below the edge is usually just not raised yet; that is a pose hint.
            .filter { (j, _) -> j !in ARM_JOINTS }
        val scale = evals.mapNotNull { it.framing?.takeIf(Framing::sizeKnown)?.sizeRatio }.let { MatchGeometry.meanOf(it) } ?: 1f
        val legsCut = cut.any { (j, p) -> j != Joint.NOSE && p.y > 1f }
        val headCut = cut.any { (j, p) -> j == Joint.NOSE && p.y < 0f }
        val left = cut.count { (_, p) -> p.x < 0f }
        val right = cut.count { (_, p) -> p.x > 1f }
        val facing = evals.first().facing
        return when {
            left > 0 && right > 0 || headCut && legsCut -> back(CUT_OFF)
            left > 0 || right > 0 -> sideways(towardImageRight = left > 0, facing, CUT_OFF)
            // Somebody standing where they are about to sit: going lower brings the head back into the picture.
            headCut && evals.any { wholeBody(it) in GOING_DOWN } -> null
            headCut -> if (scale > 1.1f) back(CUT_OFF) else hint("Tilt the phone up", HintKind.VISIBILITY, CUT_OFF)
            legsCut -> back(CUT_OFF)
            scale < TOO_SMALL -> hint(if (subject) "Come closer" else "Move the phone closer", HintKind.FRAMING, WRONG_SIZE)
            scale > TOO_BIG -> back(WRONG_SIZE)
            guideFollows -> null
            else -> place(evals, facing)
        }
    }

    private fun back(severity: Float) = hint(if (subject) "Step back" else "Move the phone back", HintKind.VISIBILITY, severity)

    private fun sideways(towardImageRight: Boolean, facing: Facing, severity: Float): CoachHint {
        // To bring somebody back in from the image left, the phone turns left.
        val text = if (subject) "Move to your ${Phrasing.subjectSide(towardImageRight, facing)}" else "Turn the phone ${if (towardImageRight) "left" else "right"}"
        return hint(text, HintKind.FRAMING, severity)
    }

    /** Only when the user put the guide somewhere: how to get the person there. */
    private fun place(evals: List<PairEval>, facing: Facing): CoachHint? {
        val nx = MatchGeometry.meanOf(evals.mapNotNull { it.framing?.nx }) ?: return null
        val ny = MatchGeometry.meanOf(evals.mapNotNull { it.framing?.ny }) ?: return null
        return when {
            abs(nx) > OFFSET_HINT && abs(nx) >= abs(ny) -> sideways(towardImageRight = nx < 0f, facing, WRONG_PLACE)
            // Too low in the picture: tilting the phone down moves everything up.
            abs(ny) > OFFSET_HINT -> hint(if (ny > 0f) "Tilt the phone down" else "Tilt the phone up", HintKind.FRAMING, WRONG_PLACE)
            else -> null
        }
    }

    // ------------------------------------------------------------------ pose

    private fun pose(e: PairEval): List<CoachHint> {
        val f = e.template.index
        wholeBody(e)?.let { return listOf(hint(it, HintKind.POSE, WHOLE_BODY, BodyPart.TORSO, f)) }
        val out = mutableListOf<CoachHint>()
        for (left in listOf(true, false)) {
            arm(e, left)?.let { (text, s) -> out += hint(text, HintKind.POSE, s, if (left) BodyPart.LEFT_ARM else BodyPart.RIGHT_ARM, f, handIsHigh(e.template, left)) }
            leg(e, left)?.let { (text, s) -> out += hint(text, HintKind.POSE, s, if (left) BodyPart.LEFT_LEG else BodyPart.RIGHT_LEG, f) }
        }
        torso(e)?.let { (text, s) -> out += hint(text, HintKind.POSE, s, BodyPart.TORSO, f) }
        head(e)?.let { (text, s) -> out += hint(text, HintKind.POSE, s, BodyPart.HEAD, f) }
        return out
    }

    /** Lying, sitting, standing and which way to face come before any single limb. */
    private fun wholeBody(e: PairEval): String? {
        val t = e.template
        if (e.facingMismatch) return if (t.facing == Facing.FRONT) "Turn to face the camera" else "Turn around"
        val torso = e.geometry[Segment.TORSO]
        if (torso != null) {
            val want = abs(MatchGeometry.leanOf(limbAngle(torso.tFrom, torso.tTo)))
            val have = abs(MatchGeometry.leanOf(limbAngle(torso.aFrom, torso.aTo)))
            if (want > LYING_DEG && have < want - 35f) return LIE_DOWN
            if (have > LYING_DEG && want < have - 35f) return "Sit or stand up"
        }
        val want = legHeight(t::iso, t.unit, t::usable) ?: return null
        val have = legHeight(e.detection::iso, e.detUnit) { e.detection.confidence(it) > 0f } ?: return null
        return when {
            want < have - LEVEL_STEP -> LOWER
            want > have + LEVEL_STEP -> if (want > STANDING_LEGS) "Stand up" else "Come up a little"
            else -> null
        }
    }

    /** Height of the hips above the lower foot in torso lengths: about 1.7 standing, 1 on a chair, 0.3 on the floor. */
    private fun legHeight(iso: (Joint) -> Vec2?, unit: Float, use: (Joint) -> Boolean): Float? {
        val hips = MatchGeometry.mean(listOf(Joint.LEFT_HIP, Joint.RIGHT_HIP).filter(use).mapNotNull(iso)) ?: return null
        val foot = listOf(Joint.LEFT_ANKLE, Joint.RIGHT_ANKLE).filter(use).mapNotNull(iso).maxByOrNull { it.y } ?: return null
        return (foot.y - hips.y) / unit
    }

    /** How much a limb is worth correcting, 0 when it is fine. */
    private fun urgency(e: PairEval, vararg segments: Segment): Float = segments.maxOf { seg ->
        val score = e.scoreOf(seg)
        val wrong = if (score == null) 0f else seg.prominence * (1f - score)
        // Every angle can be nearly right while the one thing that makes the pose hasn't been done yet.
        val undone = e.template.signature[seg]?.let { (1f - e.progressOf(seg)) * minOf(it.length, 1f) } ?: 0f
        maxOf(if (wrong > 1f - POSE_HINT_BELOW) wrong else 0f, if (undone > MIN_UNDONE) undone * 0.8f else 0f)
    }

    /** The pose has this hand at the shoulders or higher. */
    private fun handIsHigh(t: TemplateInfo, left: Boolean): Boolean {
        val wrist = t.iso(if (left) Joint.LEFT_WRIST else Joint.RIGHT_WRIST) ?: return false
        val shoulder = t.iso(if (left) Joint.LEFT_SHOULDER else Joint.RIGHT_SHOULDER) ?: return false
        return wrist.y < shoulder.y + 0.2f * t.unit
    }

    private fun arm(e: PairEval, left: Boolean): Pair<String, Float>? {
        val upperSegment = if (left) Segment.LEFT_UPPER_ARM else Segment.RIGHT_UPPER_ARM
        val foreSegment = if (left) Segment.LEFT_FOREARM else Segment.RIGHT_FOREARM
        val side = Phrasing.side(left)
        val wrist = if (left) Joint.LEFT_WRIST else Joint.RIGHT_WRIST
        val upper = e.delta(upperSegment)
        val fore = e.delta(foreSegment)
        if (foreSegment in e.template.required) {
            // Mostly a hanging arm below the edge of a portrait.
            if ((e.detection.skeleton[wrist]?.y ?: 2f) > 1f) return (destination(e, left)?.instruction(left) ?: "Raise your $side hand") to HAND_OUT
            if (fore == null) return "Show your $side hand" to HAND_OUT
        }
        val severity = urgency(e, upperSegment, foreSegment)
        if (severity <= 0f) return null
        val single = upper ?: fore ?: return null
        if (upper == null || fore == null) return lift(single, side, if (fore == null) "arm" else "hand", e, left) to severity

        val bendMissing = interiorAngle(-upper.have, Vec2.ZERO, fore.have) - interiorAngle(-upper.want, Vec2.ZERO, fore.want)
        val upperOff = (e.scoreOf(upperSegment) ?: 1f) < 0.8f || e.undone(upperSegment)
        val foreOff = (e.scoreOf(foreSegment) ?: 1f) < 0.8f || e.undone(foreSegment)
        // Where the hand has to go, seen from the shoulder.
        val hand = Delta(upper.want + fore.want, upper.have + fore.have)
        val away = hand.move.length
        val place = if (away > NEARLY) destination(e, left)?.takeIf { if (it.inTheAir) upperOff && away > FAR else foreOff || away > FAR } else null
        val text = when {
            place != null -> place.instruction(left)
            foreOff && !upperOff && bendMissing > BEND_HINT_DEG -> "Bend your $side elbow more"
            foreOff && !upperOff && bendMissing < -BEND_HINT_DEG -> "Straighten your $side arm"
            foreOff || away > FAR -> nudge(hand, side, e, left)
            else -> lift(upper, side, "elbow", e, left)
        }
        return text to severity
    }

    /** Where the hand belongs, or null when it is roughly there already or the place has no name. */
    private fun destination(e: PairEval, left: Boolean): HandPlace? {
        val t = e.template
        fun from(iso: (Joint) -> Vec2?, unit: Float) = { j: Joint -> iso(j)?.let { it / unit } }
        val others = templates.filter { it !== t }.map { from(it::iso, t.unit) }
        val want = HandPlaces(from(t::iso, t.unit), t.profile, others).of(left) ?: return null
        val have = HandPlaces(from(e.detection::iso, e.detUnit), t.profile).of(left)
        return want.takeIf { it != have }
    }

    /** The last bit of the way for a hand that is nearly right. */
    private fun nudge(hand: Delta, side: String, e: PairEval, left: Boolean): String {
        val move = hand.move
        val way = when {
            abs(move.y) >= 0.8f * abs(move.x) -> if (move.y < 0f) "higher" else "lower"
            else -> "further ${across(move.x, e, left)}"
        }
        return "${side.replaceFirstChar(Char::uppercaseChar)} hand ${if (move.length < FAR) "a little " else ""}$way"
    }

    /** "Raise", "lower", or in and out (forward and back for somebody seen from the side). */
    private fun lift(d: Delta, side: String, what: String, e: PairEval, left: Boolean): String {
        val move = d.move
        if (abs(move.y) >= 0.8f * abs(move.x)) return if (move.y < 0f) "Raise your $side $what" else "Lower your $side $what"
        return "Move your $side $what ${across(move.x, e, left)}"
    }

    private fun across(dx: Float, e: PairEval, left: Boolean): String {
        val profile = e.template.profile
        if (profile != 0) return if (sign(dx).toInt() == profile) "forward" else "back"
        val outward = if ((e.facing != Facing.BACK) == left) 1f else -1f
        return if (dx * outward > 0f) "out" else "in"
    }

    /** Wide or closed legs are a matter of both feet. */
    private fun feet(e: PairEval): String? {
        val want = abs(e.feetWanted ?: return null)
        val have = abs(e.feetNow ?: return null)
        return when {
            want > WIDE && want - have > FAR -> "Feet wide apart"
            want < CLOSED && have - want > FAR -> "Feet close together"
            else -> null
        }
    }

    /** The foot is up although the knee isn't: on the other knee, or behind. */
    private fun raisedFoot(e: PairEval, left: Boolean): String {
        val t = e.template
        val side = Phrasing.side(left).replaceFirstChar(Char::uppercaseChar)
        val hip = t.iso(if (left) Joint.LEFT_HIP else Joint.RIGHT_HIP)
        val knee = t.iso(if (left) Joint.LEFT_KNEE else Joint.RIGHT_KNEE)
        val ankle = t.iso(if (left) Joint.LEFT_ANKLE else Joint.RIGHT_ANKLE)
        val otherKnee = t.iso(if (left) Joint.RIGHT_KNEE else Joint.LEFT_KNEE)
        return when {
            ankle != null && otherKnee != null && ankle.distanceTo(otherKnee) < 0.4f * t.unit && t.profile == 0 && knee != null && ankle.y < knee.y + 0.3f * t.unit ->
                "$side foot on your ${Phrasing.side(!left)} knee"
            hip != null && knee != null && knee.y - hip.y > 0.6f * t.unit -> "$side foot up behind you"
            else -> "Lift your ${Phrasing.side(left)} foot"
        }
    }

    private fun leg(e: PairEval, left: Boolean): Pair<String, Float>? {
        val thighSegment = if (left) Segment.LEFT_THIGH else Segment.RIGHT_THIGH
        val shinSegment = if (left) Segment.LEFT_SHIN else Segment.RIGHT_SHIN
        val severity = urgency(e, thighSegment, shinSegment)
        if (e.legsUncrossed) return "Cross your legs" to maxOf(severity, UNCROSSED)
        if (severity <= 0f) return null
        feet(e)?.let { return it to severity }
        val side = Phrasing.side(left)
        val thigh = e.delta(thighSegment)
        val shin = e.delta(shinSegment)
        val foot = if (thigh != null && shin != null) Delta(thigh.want + shin.want, thigh.have + shin.have) else null
        val bend = if (thigh != null && shin != null) {
            interiorAngle(-thigh.want, Vec2.ZERO, shin.want) - interiorAngle(-thigh.have, Vec2.ZERO, shin.have)
        } else {
            0f
        }
        val text = when {
            thigh != null && thigh.move.y < -0.3f -> "Lift your $side knee"
            thigh != null && thigh.move.y > 0.3f -> "Lower your $side knee"
            foot != null && foot.move.y < -0.3f -> raisedFoot(e, left)
            bend < -BEND_HINT_DEG -> "Bend your $side knee more"
            bend > BEND_HINT_DEG -> "Straighten your $side leg"
            foot != null -> "Move your $side foot ${across(foot.move.x, e, left)}"
            thigh != null -> "Move your $side knee ${across(thigh.move.x, e, left)}"
            else -> "Move your $side foot ${across(shin?.move?.x ?: 0f, e, left)}"
        }
        return text to severity
    }

    private fun torso(e: PairEval): Pair<String, Float>? {
        val g = e.geometry[Segment.TORSO]
        val lean = e.scoreOf(Segment.TORSO)
        if (g != null && lean != null && (lean < POSE_HINT_BELOW || e.undone(Segment.TORSO))) {
            val want = MatchGeometry.leanOf(limbAngle(g.tFrom, g.tTo))
            val have = MatchGeometry.leanOf(limbAngle(g.aFrom, g.aTo))
            val text = when {
                abs(want) < UPRIGHT_DEG && abs(have) >= UPRIGHT_DEG -> "Straighten your back"
                e.template.profile != 0 -> if (sign(want - have).toInt() == e.template.profile) "Lean forward" else "Lean back"
                else -> "Lean to your ${Phrasing.subjectSide(want > have, e.facing)}"
            }
            return text to maxOf(1f - lean, urgency(e, Segment.TORSO))
        }
        return turn(e)
    }

    /** Turning the whole body changes how wide the shoulders look. */
    private fun turn(e: PairEval): Pair<String, Float>? {
        val shoulders = e.scoreOf(Segment.SHOULDER_LINE)
        val want = e.template.shoulderWidth
        val have = e.shoulderWidth ?: return null
        val severity = when {
            shoulders != null -> Segment.SHOULDER_LINE.prominence * (1f - shoulders)
            want < 0.35f && have > 0.7f -> 0.25f // side-on pose, person square to the camera
            else -> 0f
        }
        if (severity < 0.04f) return null
        val text = when {
            want > have + 0.2f -> if (e.template.facing == Facing.BACK) "Turn your back more" else "Face the camera more"
            want < have - 0.2f && e.template.turned != 0 ->
                "Turn a little to your ${Phrasing.subjectSide(e.template.turned > 0, e.facing)}"
            else -> {
                val g = e.geometry[Segment.SHOULDER_LINE] ?: return null
                // The line runs from right to left, so "to" lower than wanted means the left shoulder is too low.
                val tilt = angleDiff(limbAngle(g.aFrom, g.aTo), limbAngle(g.tFrom, g.tTo))
                if (abs(tilt) < 12f) return null
                val leftTooHigh = (g.tTo.y - g.tFrom.y) / e.template.unit > (g.aTo.y - g.aFrom.y) / e.detUnit
                "Drop your ${Phrasing.side(leftTooHigh)} shoulder"
            }
        }
        return text to severity
    }

    private fun head(e: PairEval): Pair<String, Float>? {
        val score = e.scoreOf(Segment.HEAD) ?: return null
        if (score >= HEAD_HINT_BELOW) return null
        val d = e.delta(Segment.HEAD) ?: return null
        val tilt = e.headTilt()
        val text = when {
            tilt != null && abs(tilt) > 14f -> "Tilt your head to your ${Phrasing.subjectSide(tilt > 0f, e.facing)}"
            abs(d.move.x) >= abs(d.move.y) ->
                if (abs(d.want.x) < 0.25f && e.template.shoulderWidth > 0.7f) "Look at the camera" else "Look more to your ${Phrasing.subjectSide(d.move.x > 0f, e.facing)}"
            d.move.y < 0f -> "Lift your chin"
            else -> "Lower your chin"
        }
        return text to Segment.HEAD.prominence * (1f - score)
    }

    /** Roll the head still needs, in degrees (+ = toward the image right), or null when the eyes aren't seen. */
    private fun PairEval.headTilt(): Float? {
        fun roll(iso: (Joint) -> Vec2?): Float? {
            val l = iso(Joint.LEFT_EYE) ?: return null
            val r = iso(Joint.RIGHT_EYE) ?: return null
            val (from, to) = if (l.x > r.x) r to l else l to r
            return 90f - limbAngle(from, to)
        }
        if (!detection.visible(Joint.LEFT_EYE) || !detection.visible(Joint.RIGHT_EYE)) return null
        return angleDiff(roll(template::iso) ?: return null, roll(detection::iso) ?: return null)
    }

    // ------------------------------------------------------------------ reading an evaluation

    /** Where a limb's end should be and is, seen from its start, in torso lengths of each body. */
    private class Delta(val want: Vec2, val have: Vec2) {
        val move: Vec2 = want - have
    }

    private fun PairEval.delta(segment: Segment): Delta? =
        geometry[segment]?.let { Delta((it.tTo - it.tFrom) / template.unit, (it.aTo - it.aFrom) / detUnit) }

    private fun PairEval.scoreOf(segment: Segment): Float? =
        segments.firstOrNull { it.segment == segment && it.required && it.actualAngle != null }?.score

    private fun PairEval.undone(segment: Segment): Boolean =
        template.signature[segment]?.let { (1f - progressOf(segment)) * minOf(it.length, 1f) > MIN_UNDONE } ?: false

    companion object {
        const val MAX_HINTS = 3

        private const val LOWER = "Go lower, like the picture"
        private const val LIE_DOWN = "Lie down, like the picture"
        private val GOING_DOWN = setOf(LOWER, LIE_DOWN)

        private const val CUT_OFF = 0.93f
        private const val WHOLE_BODY = 0.9f
        private const val WRONG_SIZE = 0.88f
        private const val HAND_OUT = 0.75f
        private const val WRONG_PLACE = 0.6f
        private const val UNCROSSED = 0.5f

        /** Segments scoring below this produce a pose hint. */
        private const val POSE_HINT_BELOW = 0.9f
        private const val HEAD_HINT_BELOW = 0.85f

        /** Share of a segment length that still has to be moved to make the pose. */
        private const val MIN_UNDONE = 0.15f

        private const val BEND_HINT_DEG = 20f

        /**
         * A hand further than [NEARLY] (torso lengths) from a place on the body is told that place, one that belongs in the air
         * only from [FAR] on: "a little higher" says more there.
         */
        private const val NEARLY = 0.1f
        private const val FAR = 0.45f

        /** Feet this far apart (torso lengths) make the pose, and feet closer than the other stand together. */
        private const val WIDE = 1f
        private const val CLOSED = 0.4f
        private const val UPRIGHT_DEG = 8f
        private const val LYING_DEG = 55f

        /** Hip height differences (torso lengths) that mean sitting instead of standing, and so on. */
        private const val LEVEL_STEP = 0.4f
        private const val STANDING_LEGS = 1.45f

        /** Centre offset (template body heights) from a guide the user placed. */
        private const val OFFSET_HINT = 0.2f
        private const val TOO_SMALL = 0.5f
        private const val TOO_BIG = 1.9f

        private val ARM_JOINTS = setOf(Joint.LEFT_ELBOW, Joint.RIGHT_ELBOW, Joint.LEFT_WRIST, Joint.RIGHT_WRIST)
    }
}
