package com.poseit.app.pose.scene

import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.Vec2
import com.poseit.app.pose.match.Assignment
import com.poseit.app.pose.match.MatchGeometry
import com.poseit.app.pose.match.Segment
import com.poseit.app.pose.match.fromJoints
import com.poseit.app.pose.match.isLine
import com.poseit.app.pose.match.normalLength
import com.poseit.app.pose.match.toJoints
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

/**
 * Lays the guide over the people in view: the scale and shift (never a rotation) that put the template's body where
 * the person's body is, so they only have to copy the pose and never have to hit a spot.
 *
 * Size and place are found separately, because the person usually isn't in the pose yet: the size is the weighted
 * median of body-segment length ratios, which one bent or foreshortened limb can't pull away, and the place is a
 * robust mean of the joint offsets in which torso and head weigh most and outliers fade out.
 */
object GuideFit {

    /**
     * @param figures the template's figures in SCENE space without any adjustment ([OverlayTransform.IDENTITY])
     * @param centre centre of the fitted template frame in scene units ([SceneMapping.fitFrame])
     * @param people detected people in SCENE space
     * @return where the guide belongs, or null when nobody is seen well enough to tell
     */
    fun fit(figures: List<Skeleton>, centre: Vec2, people: List<Skeleton>, sceneAspect: Float): OverlayTransform? {
        val aspect = MatchGeometry.sanitizeAspect(sceneAspect)
        val bodies = people.mapNotNull { Body.of(it, aspect, DETECTED_VISIBILITY) }
        val templates = figures.mapNotNull { Body.of(it, aspect, 0f) }
        if (bodies.isEmpty() || templates.isEmpty()) return null

        val pairs = pair(templates, bodies)
        val ratios = pairs.flatMap { (t, d) -> lengthRatios(t, d) }
        val scale = weightedMedian(ratios) ?: return null
        val limited = scale.coerceIn(OverlayTransform.MIN_SCALE, OverlayTransform.MAX_SCALE)

        val c = Vec2(centre.x * aspect, centre.y)
        val offsets = pairs.flatMap { (t, d) ->
            JOINT_WEIGHTS.mapNotNull { (joint, weight) ->
                val p = t.joints[joint] ?: return@mapNotNull null
                val q = d.joints[joint] ?: return@mapNotNull null
                Offset(q.at - (c + (p.at - c) * limited), weight * q.confidence)
            }
        }
        val shift = robustMean(offsets, spread = OUTLIER_UNITS * templates.maxOf { it.unit } * limited) ?: return null
        return OverlayTransform(offsetX = shift.x / aspect, offsetY = shift.y, scale = limited)
    }

    /** Size of [detected] relative to [template] (both scene space), or null when too little of the body is seen. */
    internal fun sizeRatio(template: Skeleton, detected: Skeleton, aspect: Float): Float? {
        val t = Body.of(template, aspect, 0f) ?: return null
        val d = Body.of(detected, aspect, DETECTED_VISIBILITY) ?: return null
        return weightedMedian(lengthRatios(t, d))
    }

    /** [fit] for a pose as the camera shows it. */
    fun fit(template: PoseTemplate, mirrored: Boolean, people: List<Skeleton>, sceneAspect: Float): OverlayTransform? = fit(
        figures = SceneMapping.templateToScene(template, sceneAspect, OverlayTransform.IDENTITY, mirrored),
        centre = SceneMapping.fitFrame(template.frameAspect, sceneAspect).center,
        people = people,
        sceneAspect = sceneAspect,
    )

    // ------------------------------------------------------------------ people to figures

    /**
     * Who stands for which figure, judged by the arrangement only: sizes relative to each other and the distances
     * between people, not where the group is in the picture.
     */
    private fun pair(templates: List<Body>, bodies: List<Body>): List<Pair<Body, Body>> {
        if (templates.size == 1) return listOf(templates[0] to bodies.maxBy { it.unit })
        val n = minOf(templates.size, bodies.size)
        val chosen = bodies.sortedByDescending { it.unit }.take(n)
        var best: List<Pair<Body, Body>> = emptyList()
        var bestCost = Float.POSITIVE_INFINITY
        for (order in Assignment.arrangements(templates.size, n)) {
            val pairs = order.mapIndexed { person, figure -> templates[figure] to chosen[person] }
            val scale = exp(pairs.map { (t, d) -> ln(d.unit / t.unit) }.average()).toFloat()
            val tc = MatchGeometry.mean(pairs.map { it.first.centre }) ?: continue
            val dc = MatchGeometry.mean(pairs.map { it.second.centre }) ?: continue
            var cost = 0f
            for ((t, d) in pairs) {
                val off = ((d.centre - dc) - (t.centre - tc) * scale) / (t.unit * scale)
                cost += off.length + 0.5f * abs(ln(d.unit / (t.unit * scale))) + FACING_COST * facingMismatch(t, d) + LIMB_COST * limbDistance(t, d)
            }
            if (cost < bestCost) {
                bestCost = cost
                best = pairs
            }
        }
        return best
    }

    private fun facingMismatch(t: Body, d: Body): Float = if (t.lookX * d.lookX < 0f) minOf(abs(t.lookX), abs(d.lookX)) else 0f

    /** Mean distance between the same joints of two bodies laid on each other, in torso lengths. */
    private fun limbDistance(t: Body, d: Body): Float {
        var sum = 0f
        var count = 0
        for ((joint, p) in t.joints) {
            val q = d.joints[joint] ?: continue
            sum += minOf(((p.at - t.centre) / t.unit).distanceTo((q.at - d.centre) / d.unit), 1.5f)
            count++
        }
        return if (count == 0) 1f else sum / count
    }

    // ------------------------------------------------------------------ size and place

    private class Weighted(val value: Float, val weight: Float)

    private fun lengthRatios(t: Body, d: Body): List<Weighted> {
        val out = mutableListOf<Weighted>()
        for (segment in Segment.entries) {
            if (segment == Segment.HIP_LINE || segment == Segment.HEAD) continue
            val tl = t.length(segment) ?: continue
            val dl = d.length(segment) ?: continue
            // A template limb that points at the camera says little about size.
            if (tl.length < MIN_VISIBLE_LENGTH * segment.normalLength * t.unit) continue
            out += Weighted(dl.length / (tl.length * segment.detectedLength), (if (segment == Segment.TORSO) TORSO_WEIGHT else 1f) * dl.confidence)
        }
        // The person's whole body against the template's: steadies the median while the person isn't in the pose yet.
        out += Weighted(d.unit / t.unit, BODY_WEIGHT)
        return out
    }

    private fun weightedMedian(values: List<Weighted>): Float? {
        val sorted = values.filter { it.value.isFinite() && it.value > 1e-3f && it.weight > 0f }.sortedBy { it.value }
        if (sorted.isEmpty()) return null
        val half = sorted.sumOf { it.weight.toDouble() }.toFloat() / 2f
        var sum = 0f
        for (v in sorted) {
            sum += v.weight
            if (sum >= half) return v.value
        }
        return sorted.last().value
    }

    private class Offset(val at: Vec2, val weight: Float)

    /** Weighted mean that is re-weighted a few times so that joints further than [spread] from it hardly count. */
    private fun robustMean(offsets: List<Offset>, spread: Float): Vec2? {
        if (offsets.isEmpty()) return null
        var mean = weightedMean(offsets) { it.weight } ?: return null
        repeat(4) {
            val current = mean
            mean = weightedMean(offsets) { o ->
                val r = o.at.distanceTo(current) / max(spread, 1e-4f)
                o.weight / (1f + r * r)
            } ?: return current
        }
        return mean
    }

    private inline fun weightedMean(offsets: List<Offset>, weight: (Offset) -> Float): Vec2? {
        var x = 0f
        var y = 0f
        var sum = 0f
        for (o in offsets) {
            val w = weight(o)
            x += o.at.x * w
            y += o.at.y * w
            sum += w
        }
        return if (sum > 1e-6f) Vec2(x / sum, y / sum) else null
    }

    // ------------------------------------------------------------------ one body

    private class Seen(val at: Vec2, val confidence: Float)
    private class Length(val length: Float, val confidence: Float)

    /** One person or template figure in isotropic scene units, with only the joints worth using. */
    private class Body(val joints: Map<Joint, Seen>, val unit: Float) {
        val centre: Vec2 = MatchGeometry.mean(ANCHORS.mapNotNull { joints[it]?.at })
            ?: MatchGeometry.mean(joints.values.map { it.at }) ?: Vec2.ZERO

        /** Which way the face points in the picture, in head widths (+ = image right). */
        val lookX: Float = run {
            val nose = joints[Joint.NOSE]?.at
            val shoulders = mid(Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER)?.at
            if (nose == null || shoulders == null) 0f else ((nose.x - shoulders.x) / (0.3f * unit)).coerceIn(-1f, 1f)
        }

        fun length(segment: Segment): Length? {
            val a = end(segment.fromJoints) ?: return null
            val b = end(segment.toJoints) ?: return null
            return Length(a.at.distanceTo(b.at), minOf(a.confidence, b.confidence))
        }

        private fun end(joints: List<Joint>): Seen? = if (joints.size == 1) this.joints[joints[0]] else mid(joints[0], joints[1])

        private fun mid(a: Joint, b: Joint): Seen? {
            val p = joints[a] ?: return null
            val q = joints[b] ?: return null
            return Seen(Vec2.mid(p.at, q.at), minOf(p.confidence, q.confidence))
        }

        companion object {
            fun of(s: Skeleton, aspect: Float, minVisibility: Float): Body? {
                val joints = HashMap<Joint, Seen>()
                for ((joint, p) in s.points) {
                    if (!MatchGeometry.isFinite(p)) continue
                    val confidence = (s.visibility[joint] ?: 1f).let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
                    if (confidence < minVisibility) continue
                    joints[joint] = Seen(Vec2(p.x * aspect, p.y), max(confidence, 0.05f))
                }
                if (ANCHORS.none { it in joints }) return null
                val unit = if (s.unit.isFinite() && s.unit > 1e-4f) s.unit else unitOf(joints) ?: return null
                return Body(joints, unit)
            }

            /**
             * Torso length of a detected person. Turning and bending only ever make a segment look shorter, so the
             * upper part of the length estimates is closest to the truth.
             */
            private fun unitOf(joints: Map<Joint, Seen>): Float? {
                val body = Body(joints, 1f)
                val lengths = Segment.entries.mapNotNull { segment ->
                    if (segment == Segment.HEAD || segment == Segment.HIP_LINE) return@mapNotNull null
                    val l = body.length(segment) ?: return@mapNotNull null
                    (l.length / (segment.normalLength * segment.detectedLength)).takeIf { l.confidence >= 0.3f && it > 1e-4f }
                }.sorted()
                if (lengths.isEmpty()) return null
                return lengths[((lengths.size - 1) * 0.7f).toInt()]
            }
        }
    }

    /**
     * How long the detector sees a segment, compared with the templates (its shoulders and hips sit a little further
     * inside the body). Medians over the rendered sample pictures, where the true size is known.
     */
    private val Segment.detectedLength: Float
        get() = when (this) {
            Segment.TORSO -> 1.03f
            Segment.SHOULDER_LINE -> 0.93f
            else -> 0.94f
        }

    private val ANCHORS = listOf(Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER, Joint.LEFT_HIP, Joint.RIGHT_HIP)

    /** Say of each joint in where the guide goes: the torso most, the head next, hands and feet hardly. */
    private val JOINT_WEIGHTS: Map<Joint, Float> = buildMap {
        ANCHORS.forEach { put(it, 1f) }
        put(Joint.NOSE, 0.8f)
        put(Joint.LEFT_ELBOW, 0.15f); put(Joint.RIGHT_ELBOW, 0.15f)
        put(Joint.LEFT_KNEE, 0.25f); put(Joint.RIGHT_KNEE, 0.25f)
        put(Joint.LEFT_WRIST, 0.05f); put(Joint.RIGHT_WRIST, 0.05f)
        put(Joint.LEFT_ANKLE, 0.15f); put(Joint.RIGHT_ANKLE, 0.15f)
    }

    private const val DETECTED_VISIBILITY = 0.15f
    private const val MIN_VISIBLE_LENGTH = 0.7f
    private const val TORSO_WEIGHT = 2.5f
    private const val BODY_WEIGHT = 2f
    private const val FACING_COST = 0.5f
    private const val LIMB_COST = 0.5f

    /** Distance (torso lengths) from the common offset at which a joint counts half. */
    private const val OUTLIER_UNITS = 0.25f
}
