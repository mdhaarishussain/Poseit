package com.poseit.app.pose.match

import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.TestFixtures.detected
import com.poseit.app.pose.Vec2
import com.poseit.app.pose.dsl.pose
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.pose.scene.GuideFit
import com.poseit.app.pose.scene.OverlayTransform
import com.poseit.app.pose.scene.SceneMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the scoring honest against what MediaPipe really sees: landmarks (numbers only) of the 34 stock photos and the
 * 99 rendered pictures of the library, found with the lite and the full model (src/test/resources/landmarks). Every
 * picture is compared with its own template and with all others, the guide fitted as in the camera. The numbers are
 * the ones [MatchThresholds] promises, with a little slack.
 */
class RealPeopleTest {

    private class Picture(val template: PoseTemplate, val people: List<Skeleton>, val aspect: Float) {
        val everybodyFound: Boolean get() = people.size >= template.figures.size
    }

    private fun load(name: String): List<Picture> {
        val lines = requireNotNull(javaClass.getResourceAsStream("/landmarks/$name.txt")).bufferedReader().readLines().iterator()
        return buildList {
            while (lines.hasNext()) {
                val (id, aspect, count) = lines.next().split(' ')
                val people = List(count.toInt()) {
                    val v = lines.next().split(' ').map(String::toFloat)
                    Skeleton(
                        points = Joint.entries.associateWith { Vec2(v[it.ordinal * 3], v[it.ordinal * 3 + 1]) },
                        visibility = Joint.entries.associateWith { v[it.ordinal * 3 + 2] },
                    )
                }
                add(Picture(requireNotNull(BuiltInPoses.byId(id)), people, aspect.toFloat()))
            }
        }
    }

    private val photos = load("photos_lite") + load("photos_full")
    private val renders = load("renders_lite") + load("renders_full")

    private fun match(template: PoseTemplate, people: List<Skeleton>, aspect: Float): MatchResult {
        val fit = GuideFit.fit(template, false, people, aspect) ?: OverlayTransform.IDENTITY
        return PoseMatcher.match(
            SceneMapping.templateToScene(template, aspect, fit), people, aspect,
            guide = GuideContext(fit.scale, SceneMapping.jointsInFrame(template)),
        )
    }

    private fun share(scores: List<Float>, threshold: Float): Float = scores.count { it >= threshold } / scores.size.toFloat()

    @Test
    fun peopleInThePoseAreAccepted() {
        // Photos whose person has every hand, elbow, knee and foot within 38 cm of the template. In the others the
        // photo was chosen for the idea of the pose and shows, for example, both hands behind the head instead of on
        // the knees: no threshold can accept those and still tell poses apart.
        val inThePose = setOf(
            "floor_lean_back", "floor_street_squat", "fun_disco_point", "lean_crossed_legs", "port_arms_crossed_smile",
            "port_chin_on_hand", "port_chin_rest", "port_collar_adjust", "port_dreamy_gaze", "port_face_frame",
            "port_hand_in_hair", "pro_headshot", "selfie_peace", "stand_collar_touch", "stand_hand_in_hair", "walk_across",
            "walk_toward_camera", "couple_forehead_touch", "couple_hold_hands_facing",
        )
        val close = photos.filter { it.template.id in inThePose }.map { match(it.template, it.people, it.aspect).score }
        assertEquals(2 * inThePose.size, close.size)
        assertTrue("easy ${share(close, MatchThresholds.EASY)}", share(close, MatchThresholds.EASY) >= 0.78f)
        assertTrue("normal ${share(close, MatchThresholds.NORMAL)}", share(close, MatchThresholds.NORMAL) >= 0.68f)

        val rendered = renders.filter { it.everybodyFound }.map { match(it.template, it.people, it.aspect).score }
        assertTrue("easy ${share(rendered, MatchThresholds.EASY)}", share(rendered, MatchThresholds.EASY) >= 0.95f)
        assertTrue("normal ${share(rendered, MatchThresholds.NORMAL)}", share(rendered, MatchThresholds.NORMAL) >= 0.90f)
        assertTrue("strict ${share(rendered, MatchThresholds.STRICT)}", share(rendered, MatchThresholds.STRICT) >= 0.85f)
    }

    @Test
    fun whereAndHowBigPeopleAreDoesNotMatter() {
        fun moved(p: Skeleton) = p.mapPoints { Vec2(0.5f + (it.x - 0.5f) * 0.6f + 0.15f, 0.5f + (it.y - 0.5f) * 0.6f + 0.1f) }
        val lost = renders.filter { it.everybodyFound && match(it.template, it.people, it.aspect).score >= MatchThresholds.NORMAL }
            .filter { match(it.template, it.people.map(::moved), it.aspect).score < MatchThresholds.NORMAL - 0.03f }
        assertTrue(lost.joinToString { it.template.id }, lost.size <= 2)
    }

    @Test
    fun otherPosesAreRejected() {
        val scores = (photos + renders).flatMap { picture ->
            BuiltInPoses.all.filter { other ->
                other.id != picture.template.id && other.category == picture.template.category &&
                    other.figures.size == picture.template.figures.size && picture.everybodyFound &&
                    apart(other, picture.template) > 0.75f
            }.map { match(it, picture.people, picture.aspect).score }
        }
        assertTrue("only ${scores.size} pairs", scores.size > 1500)
        assertTrue("normal ${share(scores, MatchThresholds.NORMAL)}", share(scores, MatchThresholds.NORMAL) < 0.032f)
        assertTrue("strict ${share(scores, MatchThresholds.STRICT)}", share(scores, MatchThresholds.STRICT) < 0.015f)
    }

    /** Biggest distance (torso lengths, 1 is about half a metre) between a joint of two templates laid on each other. */
    private fun apart(a: PoseTemplate, b: PoseTemplate): Float {
        fun figures(t: PoseTemplate) = t.figures.sortedBy { it.points.getValue(Joint.LEFT_HIP).x }.map { f ->
            val iso = f.toIsotropic(t.frameAspect)
            val centre = Vec2.mid(
                Vec2.mid(iso.getValue(Joint.LEFT_SHOULDER), iso.getValue(Joint.RIGHT_SHOULDER)),
                Vec2.mid(iso.getValue(Joint.LEFT_HIP), iso.getValue(Joint.RIGHT_HIP)),
            )
            f to iso.mapValues { (_, p) -> (p - centre) / f.unit }
        }
        return figures(a).zip(figures(b)).maxOf { (x, y) ->
            LIMB_JOINTS.filter { j -> x.first.points.getValue(j).let { it.x in 0f..1f && it.y in 0f..1f } }
                .maxOfOrNull { x.second.getValue(it).distanceTo(y.second.getValue(it)) } ?: 0f
        }
    }

    @Test
    fun justStandingInFrontOfTheCameraMatchesOnlyPlainStanding() {
        // The only poses that are nothing but standing (or a head and shoulders) as the camera sees them.
        val plain = setOf("pro_headshot", "pro_table_lean", "selfie_classic")
        val standing = listOf(0f, 12f, -12f).map { yaw ->
            detected(pose("s", "S", PoseCategory.STANDING) { figure(bodyHeight = 0.84f) { facing = yaw } }.figures.single())
        }
        val matched = BuiltInPoses.all.filter { it.figures.size == 1 }
            .filter { t -> standing.any { match(t, listOf(it), 0.75f).score >= MatchThresholds.EASY } }
            .map { it.id }.toSet()
        assertEquals(plain, matched)
    }

    private companion object {
        val LIMB_JOINTS = listOf(
            Joint.LEFT_ELBOW, Joint.RIGHT_ELBOW, Joint.LEFT_WRIST, Joint.RIGHT_WRIST,
            Joint.LEFT_KNEE, Joint.RIGHT_KNEE, Joint.LEFT_ANKLE, Joint.RIGHT_ANKLE,
        )
    }
}
