package com.poseit.app.pose.match

import com.poseit.app.pose.BodyPart
import com.poseit.app.pose.BodyProportions
import com.poseit.app.pose.Joint
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.Vec2
import com.poseit.app.pose.angleDiff
import com.poseit.app.pose.limbAngle
import com.poseit.app.pose.scene.GuideFit
import com.poseit.app.pose.toDeg
import java.util.EnumMap
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * A template segment to compare, with the template joints usable for each endpoint.
 * @param weight importance in the score, less for a segment the template shows foreshortened
 * @param soft compared when the person shows it, but not missed when they don't: the hips of a portrait, or an arm that
 *   leaves the picture anyway
 */
internal class RequiredSegment(
    val segment: Segment,
    val from: List<Joint>,
    val to: List<Joint>,
    val angle: Float,
    val weight: Float,
    val soft: Boolean,
)

/**
 * Pre-computed facts about one template figure (scene space).
 * @param shown joints the finished photo has to show; null = those that are inside the scene
 */
internal class TemplateInfo(
    val index: Int,
    val skeleton: Skeleton,
    val aspect: Float,
    private val minVisibility: Float,
    private val shown: Set<Joint>? = null,
) {

    /** Body unit (torso length) in scene heights. */
    val unit: Float = skeleton.estimatedUnit(aspect).takeIf { it.isFinite() && it > 1e-4f } ?: 0.15f

    /** Reference size for normalising framing offsets: the standing height, capped to the scene height. */
    val refHeight: Float = (unit * BodyProportions.STANDING_HEIGHT).coerceIn(0.15f, 1f)

    fun iso(j: Joint): Vec2? = skeleton[j]?.let { Vec2(it.x * aspect, it.y) }

    /**
     * Part of what the photo has to show. A template joint outside the picture (the phone hand of a selfie, the legs of
     * a portrait) can't be seen by the camera, so asking for it would be a hint nobody can follow.
     */
    fun usable(j: Joint): Boolean {
        val p = skeleton[j] ?: return false
        return skeleton.isVisible(j, minVisibility) && (shown?.contains(j) ?: MatchGeometry.inScene(p, margin = 0f))
    }

    val required: Map<Segment, RequiredSegment>

    /** Limb angles of segments the template has joints for but that are not required (e.g. legs of a portrait). */
    val optional: Map<Segment, Float>

    init {
        val req = EnumMap<Segment, RequiredSegment>(Segment::class.java)
        val opt = EnumMap<Segment, Float>(Segment::class.java)
        for (seg in Segment.entries) {
            val from = seg.fromJoints.filter(::usable)
            val to = seg.toJoints.filter(::usable)
            val a = MatchGeometry.mean(from.mapNotNull(::iso))
            val b = MatchGeometry.mean(to.mapNotNull(::iso))
            if (a != null && b != null) {
                val length = a.distanceTo(b) / (seg.normalLength * unit)
                val minimum = if (seg.isLine) MatchGeometry.MIN_LINE_FRACTION else MatchGeometry.MIN_LIMB_FRACTION
                if (length >= minimum) {
                    req[seg] = RequiredSegment(seg, from, to, limbAngle(a, b), seg.weight * lengthWeight(seg, length), isSoft(seg))
                    continue
                }
            }
            // Not required: still report the template's angle if it has the joints at all.
            val ra = MatchGeometry.mean(seg.fromJoints.mapNotNull(::iso))
            val rb = MatchGeometry.mean(seg.toJoints.mapNotNull(::iso))
            if (ra != null && rb != null) opt[seg] = limbAngle(ra, rb)
        }
        required = req
        optional = opt
    }

    /** A limb pointing at the camera has a direction that small differences swing about, so it counts less. */
    private fun lengthWeight(segment: Segment, length: Float): Float =
        if (segment.isLine) 1f else (length / Tolerance.FULL_LENGTH).coerceIn(Tolerance.MIN_WEIGHT, 1f)

    private fun isSoft(segment: Segment): Boolean = when (segment) {
        Segment.TORSO, Segment.HIP_LINE -> !usable(Joint.LEFT_KNEE) && !usable(Joint.RIGHT_KNEE)
        Segment.LEFT_UPPER_ARM -> !usable(Joint.LEFT_WRIST)
        Segment.RIGHT_UPPER_ARM -> !usable(Joint.RIGHT_WRIST)
        Segment.LEFT_THIGH -> !usable(Joint.LEFT_ANKLE)
        Segment.RIGHT_THIGH -> !usable(Joint.RIGHT_ANKLE)
        else -> false
    }

    /**
     * What makes this pose a pose: per limb, how it differs from just standing there with hanging arms (vector in
     * segment lengths). Empty for a pose that is plain standing, or a portrait without hands.
     */
    val signature: Map<Segment, Vec2>

    init {
        val outward = if (MatchGeometry.facingOf(::iso, unit) == Facing.BACK) -1f else 1f
        signature = buildMap {
            for ((seg, rs) in required) {
                if (seg.isLine || seg == Segment.HEAD || rs.soft) continue
                val a = MatchGeometry.mean(rs.from.mapNotNull(::iso)) ?: continue
                val b = MatchGeometry.mean(rs.to.mapNotNull(::iso)) ?: continue
                val difference = (b - a) / (unit * seg.normalLength) - seg.standing(outward)
                if (difference.length >= Tolerance.SIGNATURE) put(seg, difference)
            }
        }
    }

    val standsOnBothFeet: Boolean = run {
        val l = iso(Joint.LEFT_ANKLE)
        val r = iso(Joint.RIGHT_ANKLE)
        l != null && r != null && abs(l.y - r.y) < 0.3f * unit
    }

    /** True when the pose is made by the legs too, not just standing on them. */
    val legsMatter: Boolean = required.values.any { rs ->
        (rs.segment.part == BodyPart.LEFT_LEG || rs.segment.part == BodyPart.RIGHT_LEG) &&
            (abs(rs.angle) > PLAIN_LEG_DEG || rs.weight < rs.segment.weight)
    }

    /** Rough isotropic centre (torso, else all points) used for person assignment and numbering. */
    val centre: Vec2 = roughCentre(skeleton, aspect) { true }

    val facing: Facing = MatchGeometry.facingOf({ j -> if (skeleton.isVisible(j, minVisibility)) iso(j) else null }, unit)

    /** Width of the shoulders as seen, 1 = square to the camera, 0 = side-on. */
    val shoulderWidth: Float = widthOf(::iso, unit) ?: 1f

    /** Image direction (+1 right, -1 left) the body is turned to, 0 when it faces the camera or shows its back. */
    val turned: Int = run {
        fun toward(from: Joint, to: Joint): Float? = iso(to)?.let { b -> iso(from)?.let { a -> (b.x - a.x) / unit } }
        val feet = listOfNotNull(toward(Joint.LEFT_ANKLE, Joint.LEFT_FOOT), toward(Joint.RIGHT_ANKLE, Joint.RIGHT_FOOT))
        val direction = if (feet.size == 2) feet.sum() / 2f else MatchGeometry.mean(listOfNotNull(iso(Joint.LEFT_SHOULDER), iso(Joint.RIGHT_SHOULDER)))
            ?.let { m -> iso(Joint.NOSE)?.let { (it.x - m.x) / unit } } ?: 0f
        when {
            shoulderWidth > 0.97f || abs(direction) < 0.03f -> 0
            direction > 0f -> 1
            else -> -1
        }
    }

    /** [turned] for a body seen from the side, where left and right in the picture are forward and back; else 0. */
    val profile: Int = if (shoulderWidth < 0.45f) turned else 0

    /** The match of this figure when no detected person is assigned to it. */
    fun unassignedMatch(): FigureMatch = FigureMatch(
        score = 0f,
        segments = Segment.entries.mapNotNull { seg ->
            required[seg]?.let { SegmentMatch(seg, it.angle, null, 0f, 0f, required = true) }
                ?: optional[seg]?.let { SegmentMatch(seg, it, null, 0f, 0f, required = false) }
        },
        partScores = emptyMap(),
        coverage = 0f,
        detectedIndex = null,
    )

    private companion object {
        const val PLAIN_LEG_DEG = 20f
    }
}

internal fun widthOf(iso: (Joint) -> Vec2?, unit: Float): Float? {
    val l = iso(Joint.LEFT_SHOULDER) ?: return null
    val r = iso(Joint.RIGHT_SHOULDER) ?: return null
    return (l.distanceTo(r) / (2f * BodyProportions.SHOULDER_HALF * unit)).coerceAtMost(1f)
}

/** Direction of a limb of someone standing straight with their arms down; [outward] is +1 when they face the camera. */
internal fun Segment.standing(outward: Float): Vec2 = when (this) {
    Segment.TORSO -> Vec2(0f, -1f)
    Segment.LEFT_UPPER_ARM, Segment.LEFT_FOREARM -> Vec2.fromLimbAngle(5f * outward)
    Segment.RIGHT_UPPER_ARM, Segment.RIGHT_FOREARM -> Vec2.fromLimbAngle(-5f * outward)
    Segment.LEFT_THIGH, Segment.LEFT_SHIN -> Vec2.fromLimbAngle(2f * outward)
    else -> Vec2.fromLimbAngle(-2f * outward)
}

/** Pre-computed facts about one detected person (scene space). */
internal class DetectionInfo(val originalIndex: Int, val skeleton: Skeleton, val aspect: Float, private val minVisibility: Float) {
    fun iso(j: Joint): Vec2? = skeleton[j]?.let { Vec2(it.x * aspect, it.y) }

    /** Confidently detected, wherever it is. */
    fun visible(j: Joint): Boolean = skeleton.isVisible(j, minVisibility)

    /** Inside the picture. */
    fun inScene(j: Joint): Boolean = skeleton[j]?.let { MatchGeometry.inScene(it) } ?: false

    /** Confidently detected and inside the scene. */
    fun usable(j: Joint): Boolean = visible(j) && inScene(j)

    /**
     * How far to trust the position of a joint. An arm behind the back or a leg behind the other one is reported with a
     * low visibility, but MediaPipe's guess of where it is is mostly right: it counts, just less than one that is seen.
     */
    fun confidence(j: Joint): Float {
        val p = skeleton[j] ?: return 0f
        val v = skeleton.visibility[j] ?: 1f
        val seen = if (v >= minVisibility) 1f else Tolerance.HIDDEN_TRUST + (1f - Tolerance.HIDDEN_TRUST) * v / minVisibility
        return when {
            MatchGeometry.inScene(p) -> seen
            // Just past the edge, like the elbow of a selfie: a guess, but a good one. (Cut-off legs are judged as such.)
            j !in LEGS && MatchGeometry.inScene(p, Tolerance.NEAR_EDGE) -> minOf(seen, Tolerance.EDGE_TRUST)
            else -> 0f
        }
    }

    val hasUsableJoint: Boolean = Joint.entries.any(::usable)

    val centre: Vec2 = roughCentre(skeleton, aspect, ::visible)
}

private val LEGS = setOf(Joint.LEFT_KNEE, Joint.RIGHT_KNEE, Joint.LEFT_ANKLE, Joint.RIGHT_ANKLE)
private val TORSO_JOINTS = listOf(Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER, Joint.LEFT_HIP, Joint.RIGHT_HIP)

private fun roughCentre(s: Skeleton, aspect: Float, accept: (Joint) -> Boolean): Vec2 {
    fun isoOf(joints: Collection<Joint>) = joints.filter(accept).mapNotNull { j -> s[j]?.let { Vec2(it.x * aspect, it.y) } }
    return MatchGeometry.mean(isoOf(TORSO_JOINTS))
        ?: MatchGeometry.mean(isoOf(s.points.keys))
        ?: MatchGeometry.mean(s.points.values.map { Vec2(it.x * aspect, it.y) })
        ?: Vec2(0.5f * aspect, 0.5f)
}

/** Isotropic endpoints of a matched segment in the template (t*) and in the detection (a*). */
internal class SegmentGeometry(val tFrom: Vec2, val tTo: Vec2, val aFrom: Vec2, val aTo: Vec2, val confidence: Float)

/**
 * Framing of a detected person relative to the template figure.
 * @param nx horizontal offset of the detection (+ = too far toward the image right), in template body heights
 * @param ny vertical offset (+ = too low in the image), in template body heights
 * @param sizeRatio detected size / template size (1 = same size)
 * @param sizeKnown false when no segment was available to compare sizes
 * @param score 0..1 framing quality
 */
internal class Framing(val nx: Float, val ny: Float, val sizeRatio: Float, val sizeKnown: Boolean, val score: Float)

/** Compares one template figure with one detected person. See [PoseMatcher.match] for the scoring formula. */
internal class PairEval(val template: TemplateInfo, val detection: DetectionInfo, guideScale: Float = 1f) {

    val geometry: Map<Segment, SegmentGeometry>
    val segments: List<SegmentMatch>

    /** Template joints of required segments that are out of the picture. */
    val missingJoints: Set<Joint>

    val sizeRatio: Float

    /** Body unit of the detected person, in scene heights. */
    val detUnit: Float

    /** Weighted mean of the segment scores. */
    val shape: Float

    /** How much of the score the single worst limb leaves: one plainly wrong arm can't hide behind the rest. */
    val worstFactor: Float
    val coverage: Float
    val coverageFactor: Float

    /** Penalty when the head or the feet are cut off although the pose shows them (a spoilt photo). */
    val criticalFactor: Float
    val framing: Framing?
    val score: Float

    /** See [progressFromStanding]. */
    val progress: Float

    /** Pose similarity without framing (used for person assignment). */
    val poseQuality: Float
    val partScores: Map<BodyPart, Float>

    /** Facing of the detected person (UNKNOWN when ambiguous). */
    val detectedFacing: Facing

    /** True when the person clearly shows their back instead of their front, or the other way round. */
    val facingMismatch: Boolean

    /** The template's feet are crossed and the person's aren't. */
    val legsUncrossed: Boolean

    /** How far apart the feet of a pose that stands on both are, wanted and now, in torso lengths; null for other poses. */
    val feetWanted: Float?
    val feetNow: Float?

    /** Facing used to translate image directions: detection, else template, else front. */
    val facing: Facing

    /** Width of the person's shoulders as seen, 1 = square to the camera; null when they aren't seen. */
    val shoulderWidth: Float?
        get() = widthOf({ j -> if (detection.visible(j)) detection.iso(j) else null }, detUnit)

    init {
        val t = template
        val d = detection
        val geo = EnumMap<Segment, SegmentGeometry>(Segment::class.java)
        val missing = mutableSetOf<Joint>()

        // 1. Geometry of every required segment, using the joints both poses have in the picture.
        for ((seg, rs) in t.required) {
            if (!rs.soft) missing += (rs.from + rs.to).filterNot(d::inScene)
            val from = rs.from.filter { d.confidence(it) > 0f }
            val to = rs.to.filter { d.confidence(it) > 0f }
            if (from.isEmpty() || to.isEmpty()) continue
            val tFrom = MatchGeometry.mean(from.mapNotNull(t::iso)) ?: continue
            val tTo = MatchGeometry.mean(to.mapNotNull(t::iso)) ?: continue
            val aFrom = MatchGeometry.mean(from.mapNotNull(d::iso)) ?: continue
            val aTo = MatchGeometry.mean(to.mapNotNull(d::iso)) ?: continue
            geo[seg] = SegmentGeometry(tFrom, tTo, aFrom, aTo, minOf(from.maxOf(d::confidence), to.maxOf(d::confidence)))
        }
        geometry = geo
        missingJoints = missing

        // 2. Relative size, robust against limbs that point at the camera.
        val ratio = GuideFit.sizeRatio(t.skeleton, d.skeleton, t.aspect)
        val sizeKnown = ratio != null
        sizeRatio = (ratio ?: 1f).coerceIn(0.05f, 20f)
        detUnit = t.unit * sizeRatio

        // 3. Per-segment scores.
        val matches = mutableListOf<SegmentMatch>()
        var hardWeight = 0f
        var seenWeight = 0f
        var comparedWeight = 0f
        var weightedScore = 0f
        var worst = 0f
        val partWeights = EnumMap<BodyPart, Float>(BodyPart::class.java)
        val partSums = EnumMap<BodyPart, Float>(BodyPart::class.java)
        for (seg in Segment.entries) {
            val rs = t.required[seg]
            if (rs == null) {
                t.optional[seg]?.let { matches += SegmentMatch(seg, it, null, 0f, 0f, required = false) }
                continue
            }
            val counts = !rs.soft && seg.part != BodyPart.LEFT_LEG && seg.part != BodyPart.RIGHT_LEG
            if (counts) hardWeight += rs.weight
            val g = geo[seg]
            if (g == null) {
                matches += SegmentMatch(seg, rs.angle, null, 0f, 0f, required = !rs.soft)
                continue
            }
            val tAngle = limbAngle(g.tFrom, g.tTo)
            val aAngle = limbAngle(g.aFrom, g.aTo)
            val error = angleDiff(aAngle, tAngle)
            val s = score(seg, abs(error), chordDegrees(seg, g))
            matches += SegmentMatch(seg, tAngle, aAngle, error, s, required = true)
            val weight = rs.weight * g.confidence
            worst = maxOf(worst, seg.prominence * (rs.weight / seg.weight) * g.confidence * (1f - s))
            if (counts) seenWeight += rs.weight
            comparedWeight += weight
            weightedScore += weight * s
            partWeights[seg.part] = (partWeights[seg.part] ?: 0f) + weight
            partSums[seg.part] = (partSums[seg.part] ?: 0f) + weight * s
        }
        segments = matches
        shape = if (comparedWeight > 0f) weightedScore / comparedWeight else 0f
        worstFactor = 1f - Tolerance.WORST_LIMB * worst
        coverage = if (hardWeight > 0f) (seenWeight / hardWeight).coerceIn(0f, 1f) else if (comparedWeight > 0f) 1f else 0f
        coverageFactor = MatchGeometry.smoothstep(Tolerance.COVERAGE_ZERO, Tolerance.COVERAGE_FULL, coverage)
        criticalFactor = (if (Joint.NOSE in missing) Tolerance.HEAD_CUT_OFF else 1f) * cutLegsFactor(missing)
        partScores = partWeights.mapValues { (part, w) -> if (w > 0f) (partSums[part] ?: 0f) / w else 0f }

        // 4. Facing, also for turning image directions into the subject's own left/right.
        detectedFacing = MatchGeometry.facingOf({ j -> if (d.visible(j)) d.iso(j) else null }, detUnit)
        facingMismatch = t.facing != Facing.UNKNOWN && detectedFacing != Facing.UNKNOWN && t.facing != detectedFacing
        facing = when {
            detectedFacing != Facing.UNKNOWN -> detectedFacing
            t.facing != Facing.UNKNOWN -> t.facing
            else -> Facing.FRONT
        }

        progress = progressFromStanding()
        feetWanted = if (t.profile == 0 && t.standsOnBothFeet) feetApart(t::iso, t.unit) else null
        feetNow = feetApart(d::iso, detUnit)
        legsUncrossed = (feetWanted ?: 1f) < -CROSSED && (feetNow ?: 0f) > CLEARLY_APART
        poseQuality = shape * worstFactor * coverageFactor * MatchGeometry.lerp(Tolerance.STANDING_SCORE, 1f, MatchGeometry.smoothstep(Tolerance.PROGRESS_ZERO, Tolerance.PROGRESS_FULL, progress)) * (if (facingMismatch) Tolerance.WRONG_FACING else 1f) * (if (legsUncrossed) Tolerance.UNCROSSED else 1f)

        // 5. Framing: anchor on the torso joints both poses show, compare position and size.
        framing = computeFraming(sizeKnown, guideScale)
        score = (poseQuality * criticalFactor * (1f - Tolerance.FRAMING_SAY * (1f - (framing?.score ?: 1f)))).coerceIn(0f, 1f)
    }

    /** How far the left ankle is on its own side of the right one, in torso lengths; negative = crossed. */
    private fun feetApart(iso: (Joint) -> Vec2?, unit: Float): Float? {
        val l = iso(Joint.LEFT_ANKLE) ?: return null
        val r = iso(Joint.RIGHT_ANKLE) ?: return null
        return (l.x - r.x) * (if (facing == Facing.BACK) -1f else 1f) / unit
    }

    /**
     * How far the person has come from just standing there (0) to the pose (1), over the limbs that make the pose.
     * Without this, "one foot on the wall" would be matched by anybody who stands in front of the camera, because
     * everything except one shin is right.
     */
    private fun progressFromStanding(): Float {
        var sum = 0f
        var weight = 0f
        var least = 1f
        for ((seg, difference) in template.signature) {
            val g = geometry[seg] ?: continue
            val w = seg.weight * minOf(difference.length, 1f) * g.confidence
            val done = progressOf(seg)
            sum += w * done
            weight += w
            if (g.confidence == 1f) least = minOf(least, done)
        }
        return if (weight > 0f) MatchGeometry.lerp(sum / weight, least, Tolerance.LEAST_LIMB_SAY) else 1f
    }

    /** [progress] of one limb of the template's signature; 1 for any other. */
    fun progressOf(segment: Segment): Float {
        val difference = template.signature[segment] ?: return 1f
        val g = geometry[segment] ?: return 0f
        val outward = if (facing == Facing.BACK) -1f else 1f
        val moved = (g.aTo - g.aFrom) / (detUnit * segment.normalLength) - segment.standing(outward)
        return (moved.dot(difference) / difference.dot(difference)).coerceIn(-0.5f, 1f)
    }

    /**
     * The error of a limb is the smaller of its angle error and the angle a full-length limb would have to be off to
     * put its end as far from the right place. So a limb that points at the camera in either pose isn't judged by a
     * direction that means nothing. Lines across the body and the head are judged by the second one alone: turning
     * the body or the head changes their length, not their angle.
     */
    private fun score(segment: Segment, angleError: Float, chord: Float): Float {
        val (error, limits) = when (segment) {
            Segment.HEAD -> chord to Tolerance.HEAD
            Segment.SHOULDER_LINE, Segment.HIP_LINE -> chord to Tolerance.LINE
            Segment.TORSO -> angleError to Tolerance.TORSO
            Segment.LEFT_UPPER_ARM, Segment.RIGHT_UPPER_ARM -> minOf(angleError, chord) to Tolerance.UPPER_ARM
            Segment.LEFT_FOREARM, Segment.RIGHT_FOREARM -> minOf(angleError, chord) to Tolerance.FOREARM
            Segment.LEFT_THIGH, Segment.LEFT_SHIN, Segment.RIGHT_THIGH, Segment.RIGHT_SHIN -> minOf(angleError, chord) to Tolerance.LEG
        }
        return MatchGeometry.segmentScore(error, limits.first, limits.second)
    }

    private fun chordDegrees(segment: Segment, g: SegmentGeometry): Float {
        val want = (g.tTo - g.tFrom) / (template.unit * segment.normalLength)
        val have = (g.aTo - g.aFrom) / (detUnit * segment.normalLength)
        return 2f * asin((want.distanceTo(have) / 2f).coerceAtMost(1f)).toDeg()
    }

    /** What is left of the score when the picture cuts the legs off although the pose shows them. */
    private fun cutLegsFactor(missing: Set<Joint>): Float = when {
        Joint.LEFT_KNEE in missing || Joint.RIGHT_KNEE in missing -> if (template.legsMatter) Tolerance.LEGS_CUT_OFF else Tolerance.PLAIN_LEGS_CUT_OFF
        Joint.LEFT_ANKLE in missing || Joint.RIGHT_ANKLE in missing -> Tolerance.FEET_CUT_OFF
        else -> 1f
    }

    private fun computeFraming(sizeKnown: Boolean, guideScale: Float): Framing? {
        val t = template
        val d = detection
        val common = Joint.entries.filter { t.usable(it) && d.inScene(it) }.toSet()
        val anchorJoints = when {
            common.containsAll(TORSO_JOINTS) -> TORSO_JOINTS
            Joint.LEFT_SHOULDER in common && Joint.RIGHT_SHOULDER in common -> listOf(Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER)
            Joint.LEFT_HIP in common && Joint.RIGHT_HIP in common -> listOf(Joint.LEFT_HIP, Joint.RIGHT_HIP)
            else -> common.toList()
        }
        val tAnchor = MatchGeometry.mean(anchorJoints.mapNotNull(t::iso)) ?: return null
        val dAnchor = MatchGeometry.mean(anchorJoints.mapNotNull(d::iso)) ?: return null
        val nx = (dAnchor.x - tAnchor.x) / t.refHeight
        val ny = (dAnchor.y - tAnchor.y) / t.refHeight
        val offsetScore = 1f - MatchGeometry.smoothstep(Tolerance.OFFSET_OK, Tolerance.OFFSET_ZERO, sqrt(nx * nx + ny * ny))
        val size = sizeRatio * guideScale
        val sizeScore = if (sizeKnown) 1f - MatchGeometry.smoothstep(Tolerance.SIZE_LOG_OK, Tolerance.SIZE_LOG_ZERO, abs(ln(size))) else 1f
        return Framing(nx, ny, size, sizeKnown, offsetScore * sizeScore)
    }

    private companion object {
        const val CROSSED = 0.1f
        const val CLEARLY_APART = 0.2f
    }

    fun toFigureMatch(): FigureMatch = FigureMatch(
        score = score,
        segments = segments,
        partScores = partScores,
        coverage = coverage,
        detectedIndex = detection.originalIndex,
    )
}

/**
 * Tolerances of the comparison. They come from landmarks of 34 photos of real people and the 99 rendered sample
 * pictures (lite and full model), compared with their own and with other templates; see [MatchThresholds]. The result
 * hardly depends on any single value: a random search over all of them found a flat optimum around these.
 */
private object Tolerance {
    /** Below this share of its normal length a template limb counts less, down to [MIN_WEIGHT]. */
    const val FULL_LENGTH = 0.65f
    const val MIN_WEIGHT = 0.4f

    /** Trust in a joint that MediaPipe says is hidden, and in one just past the edge of the picture. */
    const val HIDDEN_TRUST = 0.4f
    const val EDGE_TRUST = 0.5f
    const val NEAR_EDGE = 0.15f

    // Degrees off that still count as right, and that count as completely wrong. People copy legs and the torso more
    // exactly than arms, and forearms are the least certain.
    val UPPER_ARM = 18f to 75f
    val FOREARM = 20f to 72f
    val LEG = 14f to 60f
    val TORSO = 12f to 40f
    val HEAD = 28f to 80f
    val LINE = 20f to 80f

    const val WORST_LIMB = 0.35f
    const val WRONG_FACING = 0.7f
    const val UNCROSSED = 0.65f

    /** Share of the arms, head and torso that has to be in the picture: nothing counts below, all is well above. */
    const val COVERAGE_ZERO = 0.35f
    const val COVERAGE_FULL = 0.8f

    const val HEAD_CUT_OFF = 0.6f
    const val FEET_CUT_OFF = 0.9f
    const val PLAIN_LEGS_CUT_OFF = 0.85f
    const val LEGS_CUT_OFF = 0.6f

    /** A limb further than this (segment lengths, about 17 degrees) from plain standing makes the pose. */
    const val SIGNATURE = 0.3f
    const val STANDING_SCORE = 0.42f

    /** Say of the limb that is furthest from done, so a raised arm can't stand in for the foot on the wall. */
    const val LEAST_LIMB_SAY = 0.2f
    const val PROGRESS_ZERO = 0.2f
    const val PROGRESS_FULL = 0.65f

    const val FRAMING_SAY = 0.4f

    /** Centre offset (template body heights) that doesn't matter / counts fully. */
    const val OFFSET_OK = 0.12f
    const val OFFSET_ZERO = 0.6f

    /** |ln(size)| that doesn't matter (half to nearly twice the size) / counts fully. */
    val SIZE_LOG_OK = ln(1.9f)
    val SIZE_LOG_ZERO = ln(3.2f)
}
