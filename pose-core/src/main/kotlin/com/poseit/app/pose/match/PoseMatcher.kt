package com.poseit.app.pose.match

import com.poseit.app.pose.BodyPart
import com.poseit.app.pose.Joint
import com.poseit.app.pose.Skeleton

/** Who should act on framing hints ("step left" vs "move the phone left"). */
enum class FramingAudience { SUBJECT, PHOTOGRAPHER }

/**
 * How the guide was laid over the people, given when it follows them ([com.poseit.app.pose.scene.GuideFit]).
 * @param scale size of the guide relative to the template's own frame
 * @param shown per template figure, the joints inside the template's own frame: what the finished photo has to show
 */
class GuideContext(val scale: Float, val shown: List<Set<Joint>>)

/**
 * Match scores that count as "the pose is right", from data: landmarks of 34 stock photos of people posing and of the 99
 * rendered sample pictures, each found with the lite and the full MediaPipe model and compared with its own template
 * and with every other template of its category in which a hand, elbow, knee or foot is at least 38 cm elsewhere.
 *
 * | accepted (lite / full model)                         | EASY      | NORMAL      | STRICT      |
 * |------------------------------------------------------|-----------|-------------|-------------|
 * | the 19 photos whose person really is in the pose     | 79 / 84 % | 74 / 68 %   | 42 / 58 %   |
 * | all 34 photos (15 show a visibly different pose)     | 53 / 59 % | 47 / 47 %   | 26 / 38 %   |
 * | rendered pictures in which everybody is found        | 96 / 99 % | 90 / 92 %   | 86 / 89 %   |
 * | an honest try, every limb off by 16 degrees (sigma)  | 99 %      | 96 %        | 88 %        |
 * | other poses                                          | 9 / 9 %   | 3.3 / 2.6 % | 1.0 / 1.0 % |
 *
 * Somebody who just stands there with hanging arms passes at none of them, except for poses that are just that.
 */
object MatchThresholds {
    const val EASY = 0.55f
    const val NORMAL = 0.68f
    const val STRICT = 0.80f
}

data class MatchConfig(
    /** Joints below this visibility are treated as hidden: their estimated position counts less. */
    val minVisibility: Float = 0.5f,
    /** Overall score at/above which the pose counts as matched (the user's strictness setting) -> PERFECT hint. */
    val perfectScore: Float = MatchThresholds.NORMAL,
)

/**
 * A comparable body segment. Some are "virtual" (built from midpoints), e.g. [TORSO] = mid-hip -> mid-shoulder,
 * [HEAD] = mid-shoulder -> nose. [weight] is the importance in the overall score.
 */
enum class Segment(val label: String, val part: BodyPart, val weight: Float) {
    TORSO("torso", BodyPart.TORSO, 1.6f),
    HEAD("head", BodyPart.HEAD, 0.6f),
    SHOULDER_LINE("shoulders", BodyPart.TORSO, 0.6f),
    HIP_LINE("hips", BodyPart.TORSO, 0.5f),
    LEFT_UPPER_ARM("left upper arm", BodyPart.LEFT_ARM, 1.2f),
    LEFT_FOREARM("left forearm", BodyPart.LEFT_ARM, 1.0f),
    RIGHT_UPPER_ARM("right upper arm", BodyPart.RIGHT_ARM, 1.2f),
    RIGHT_FOREARM("right forearm", BodyPart.RIGHT_ARM, 1.0f),
    LEFT_THIGH("left thigh", BodyPart.LEFT_LEG, 1.2f),
    LEFT_SHIN("left shin", BodyPart.LEFT_LEG, 1.0f),
    RIGHT_THIGH("right thigh", BodyPart.RIGHT_LEG, 1.2f),
    RIGHT_SHIN("right shin", BodyPart.RIGHT_LEG, 1.0f),
}

/**
 * @param templateAngle limb angle (see [com.poseit.app.pose.limbAngle]) of the segment in the template
 * @param actualAngle limb angle in the detected pose, or null if not visible
 * @param error signed angular error actual - template in degrees (0 if not visible)
 * @param score 0..1 (0 when not visible)
 * @param required false when the template itself doesn't have this segment inside the frame (e.g. legs of a portrait)
 */
data class SegmentMatch(
    val segment: Segment,
    val templateAngle: Float,
    val actualAngle: Float?,
    val error: Float,
    val score: Float,
    val required: Boolean = true,
)

/**
 * Match of one template figure.
 * @param score 0..1 similarity, already penalised for low [coverage]
 * @param partScores 0..1 per body part (for colouring the overlay); parts not evaluated are absent
 * @param coverage weighted fraction of the required segments that were visible
 * @param detectedIndex index into the detected-people list that was assigned to this figure, or null
 */
data class FigureMatch(
    val score: Float,
    val segments: List<SegmentMatch>,
    val partScores: Map<BodyPart, Float>,
    val coverage: Float,
    val detectedIndex: Int?,
)

enum class HintKind { NO_PERSON, MISSING_PERSON, FRAMING, VISIBILITY, POSE, PERFECT }

/**
 * A coaching instruction.
 * @param text short on-screen text, e.g. "Left hand to your waist"
 * @param speech what the voice coach says (defaults to text)
 * @param severity 0..1, how far off this is (used for sorting / colouring)
 * @param figureIndex which template figure it refers to (multi-person poses), or null
 * @param raisesArm whoever follows it lifts a hand to the shoulders or higher, which mustn't count as "raise a hand to start"
 */
data class CoachHint(
    val text: String,
    val kind: HintKind,
    val severity: Float,
    val part: BodyPart? = null,
    val figureIndex: Int? = null,
    val speech: String = text,
    val raisesArm: Boolean = false,
)

/**
 * @param score overall 0..1 (mean of figure scores; 0 when nobody is detected)
 * @param figures one entry per TEMPLATE figure, same order
 * @param hints most important first, at most ~3, never empty (PERFECT hint when matched)
 */
data class MatchResult(
    val score: Float,
    val figures: List<FigureMatch>,
    val hints: List<CoachHint>,
    val peopleDetected: Int,
) {
    companion object {
        val EMPTY = MatchResult(0f, emptyList(), emptyList(), 0)
    }
}

object PoseMatcher {

    /**
     * Compares detected people with the template figures.
     *
     * Never throws: empty lists, missing joints, NaN coordinates and odd configs all produce a valid result.
     *
     * SCORING (per template figure and assigned person, in isotropic scene units, x * sceneAspect)
     * - Segments: TORSO = mid-hip -> mid-shoulder, HEAD = mid-shoulder -> nose, SHOULDER_LINE = right -> left shoulder,
     *   HIP_LINE = right -> left hip, limbs from their joint pairs.
     * - A template segment is REQUIRED when the finished photo shows it: its joints are in the template's own frame
     *   ([GuideContext.shown]), or in the scene when the user placed the guide. Hips of a portrait and arms that leave
     *   the picture are compared when seen but not missed otherwise.
     * - Each segment scores 1 within a tolerance and 0 beyond a limit (degrees), smooth in between. A limb that points
     *   at the camera is judged by where its end is, not by its angle. Hidden joints count with less weight.
     * - `shape` = weighted mean of the segment scores. `worstFactor` = 1 - 0.35 * the worst limb's error, so one
     *   plainly wrong arm fails although everything else is right.
     * - `progress` = how far the person has come from plain standing to the pose, over the limbs that make this pose.
     *   Without it "one foot on the wall" would be matched by anybody standing in front of the camera.
     * - Cut-off heads and legs, and showing the back instead of the front, multiply the score down.
     * - Where the person stands and how big they are hardly matters: from half to nearly twice the guide's size is fine.
     * - Overall score = mean of the figure scores. A figure without a person scores 0, unless it stands so close to
     *   another one that MediaPipe regularly sees the two as one body (a hug); then it is left out.
     *
     * MULTI-PERSON: people are assigned to figures by exhaustive search over pose similarity and distance; every figure
     * gets a person while people remain.
     *
     * HINTS (at most 3, most useful first, never empty): see [HintBuilder]; a single PERFECT when the score reaches
     * [MatchConfig.perfectScore] and nobody is missing.
     *
     * @param templateFigures template figures in SCENE space (see [com.poseit.app.pose.scene.SceneMapping.templateToScene])
     * @param detected detected people in SCENE space (see [com.poseit.app.pose.detect.LandmarkMapping.toScene])
     * @param sceneAspect scene width / height – needed to measure angles correctly
     * @param audience who acts on framing hints
     * @param mirroredView true when the user sees the scene mirrored (front-camera preview); only affects the
     *   naming of people from left to right, never the anatomical sides or the scoring
     * @param guide how the guide follows the people; null when the user placed it
     */
    fun match(
        templateFigures: List<Skeleton>,
        detected: List<Skeleton>,
        sceneAspect: Float,
        audience: FramingAudience = FramingAudience.SUBJECT,
        config: MatchConfig = MatchConfig(),
        mirroredView: Boolean = false,
        guide: GuideContext? = null,
    ): MatchResult = try {
        compute(templateFigures, detected, sceneAspect, audience, config, mirroredView, guide)
    } catch (e: RuntimeException) {
        // Last line of defence for the camera loop: a bad frame must never crash the app.
        MatchResult(
            score = 0f,
            figures = templateFigures.map { FigureMatch(0f, emptyList(), emptyMap(), 0f, null) },
            hints = listOf(CoachHint(FALLBACK_TEXT, HintKind.POSE, 0f)),
            peopleDetected = 0,
        )
    }

    private const val FALLBACK_TEXT = "Copy the outline"

    private fun compute(
        templateFigures: List<Skeleton>,
        detected: List<Skeleton>,
        sceneAspect: Float,
        audience: FramingAudience,
        config: MatchConfig,
        mirroredView: Boolean,
        guide: GuideContext?,
    ): MatchResult {
        val aspect = MatchGeometry.sanitizeAspect(sceneAspect)
        val cfg = sanitize(config)
        val templates = templateFigures.mapIndexed { i, s -> TemplateInfo(i, MatchGeometry.sanitize(s), aspect, cfg.minVisibility, guide?.shown?.getOrNull(i)) }
        val people = detected.mapIndexedNotNull { i, s ->
            DetectionInfo(i, MatchGeometry.sanitize(s), aspect, cfg.minVisibility).takeIf { it.hasUsableJoint }
        }
        val hints = HintBuilder(audience, templates, mirroredView, guideFollows = guide != null)

        if (templates.isEmpty()) {
            return MatchResult(0f, emptyList(), listOf(if (people.isEmpty()) hints.noPerson() else hints.noPose()), people.size)
        }
        if (people.isEmpty()) {
            return MatchResult(0f, templates.map { it.unassignedMatch() }, listOf(hints.noPerson()), 0)
        }

        val evals = templates.map { t -> people.map { d -> PairEval(t, d, guide?.scale ?: 1f) } }
        val cost = Array(templates.size) { i ->
            val t = templates[i]
            FloatArray(people.size) { j ->
                val e = evals[i][j]
                val distance = (t.centre.distanceTo(people[j].centre) / t.refHeight).coerceAtMost(MAX_ASSIGN_DISTANCE)
                (1f - e.poseQuality) + 0.5f * distance
            }
        }
        val assignment = Assignment.solve(cost, people.size)
        val assigned = templates.indices.map { i -> assignment[i].takeIf { it >= 0 }?.let { evals[i][it] } }

        // Two people in a tight hug are often seen as one body. Whoever is hidden that way isn't asked for.
        val expected = templates.indices.filter { i -> assigned[i] != null || !hiddenByNeighbour(i, templates, assigned) }

        val figures = assigned.mapIndexed { i, e -> e?.toFigureMatch() ?: templates[i].unassignedMatch() }
        val score = (expected.sumOf { figures[it].score.toDouble() } / expected.size).toFloat().coerceIn(0f, 1f)
        val matched = score >= cfg.perfectScore && expected.all { assigned[it] != null }
        val hintList = if (matched) listOf(hints.perfect()) else hints.build(assigned, expected.size)
        return MatchResult(score, figures, hintList, people.size)
    }

    private fun hiddenByNeighbour(figure: Int, templates: List<TemplateInfo>, assigned: List<PairEval?>): Boolean {
        val t = templates[figure]
        return templates.any { o ->
            o.index != figure && assigned[o.index] != null && t.centre.distanceTo(o.centre) < OVERLAP_UNITS * (t.unit + o.unit) / 2f
        }
    }

    /** Figures whose torsos are closer than this many torso lengths are regularly detected as one person. */
    private const val OVERLAP_UNITS = 0.8f

    /** Normalised centre distance cap used by the assignment cost. */
    private const val MAX_ASSIGN_DISTANCE = 4f

    private fun sanitize(c: MatchConfig): MatchConfig {
        val defaults = MatchConfig()
        return MatchConfig(
            minVisibility = if (c.minVisibility.isFinite()) c.minVisibility.coerceIn(0.01f, 1f) else defaults.minVisibility,
            perfectScore = if (c.perfectScore.isFinite()) c.perfectScore.coerceIn(0f, 1f) else defaults.perfectScore,
        )
    }
}
