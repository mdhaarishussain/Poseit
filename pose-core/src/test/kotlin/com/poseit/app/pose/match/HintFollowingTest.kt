package com.poseit.app.pose.match

import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.Vec2
import com.poseit.app.pose.dsl.pose
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.pose.scene.GuideFit
import com.poseit.app.pose.scene.OverlayTransform
import com.poseit.app.pose.scene.SceneMapping
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Somebody stands in front of the camera and does nothing but what the top hint says, moving only the body part it names
 * about two thirds of the way. For every pose of the library this has to end in a match, within a few hints.
 */
class HintFollowingTest {

    @Test
    fun followingTheHintsLeadsToEveryPose() {
        val stuck = mutableListOf<String>()
        val wrong = mutableListOf<String>()
        val texts = mutableSetOf<String>()
        for (template in BuiltInPoses.all) {
            val shown = SceneMapping.jointsInFrame(template)
            val people = template.figures.mapIndexed { i, f ->
                Actor(f, template.frameAspect, portrait = Joint.LEFT_KNEE !in shown[i] && Joint.RIGHT_KNEE !in shown[i])
            }
            val said = mutableListOf<String>()
            var matched = false
            while (!matched && said.size < MAX_HINTS_PER_PERSON * people.size) {
                val result = match(template, people.map(Actor::skeleton))
                val hint = result.hints.first()
                matched = hint.kind == HintKind.PERFECT
                if (matched) break
                said += hint.text
                texts += hint.text.substringAfter(": ")
                people[hint.figureIndex ?: 0].follow(hint.text.substringAfter(": ").lowercase())?.let { wrong += "${template.id}: $it" }
            }
            if (!matched) stuck += "${template.id}: ${said.takeLast(6)}"
        }
        assertTrue("stuck in\n" + stuck.joinToString("\n"), stuck.isEmpty())
        assertTrue("hints that point the wrong way:\n" + wrong.joinToString("\n"), wrong.isEmpty())
        val long = texts.filter { it.split(' ').size > 6 }
        assertTrue("too long to follow at a glance: $long", long.isEmpty())
    }

    private fun match(template: PoseTemplate, people: List<Skeleton>): MatchResult {
        val aspect = template.frameAspect
        val fit = GuideFit.fit(template, false, people, aspect) ?: OverlayTransform.IDENTITY
        return PoseMatcher.match(
            SceneMapping.templateToScene(template, aspect, fit), people, aspect,
            guide = GuideContext(fit.scale, SceneMapping.jointsInFrame(template)),
        )
    }

    /** A body as offsets from joint to joint, in torso lengths, so that single parts can be moved. */
    private class Body(points: (Joint) -> Vec2) {
        val limbs = MOVING.associateWith { points(it) - points(PARENT.getValue(it)) }.toMutableMap()
        private val hip = Vec2.mid(points(Joint.LEFT_HIP), points(Joint.RIGHT_HIP))
        private val neck = Vec2.mid(points(Joint.LEFT_SHOULDER), points(Joint.RIGHT_SHOULDER))
        var back = neck - hip
        var shoulders = points(Joint.LEFT_SHOULDER) - neck
        var hips = points(Joint.LEFT_HIP) - hip
        val head = Joint.FACE.associateWith { points(it) - neck }.toMutableMap()
    }

    private class Actor(private val template: Skeleton, private val aspect: Float, private val portrait: Boolean) {
        private fun at(s: Skeleton, a: Float, j: Joint) = s.points.getValue(j).let { Vec2(it.x * a, it.y) } / s.unit
        private val want = Body { at(template, aspect, it) }
        private val have = pose("s", "S", PoseCategory.STANDING) { figure { } }.figures.single().let { s -> Body { at(s, 0.75f, it) } }

        fun skeleton(): Skeleton {
            val neck = have.back
            val p = HashMap<Joint, Vec2>()
            p[Joint.LEFT_SHOULDER] = neck + have.shoulders
            p[Joint.RIGHT_SHOULDER] = neck - have.shoulders
            p[Joint.LEFT_HIP] = have.hips
            p[Joint.RIGHT_HIP] = -have.hips
            have.head.forEach { (j, o) -> p[j] = neck + o }
            MOVING.forEach { p[it] = p.getValue(PARENT.getValue(it)) + have.limbs.getValue(it) }
            fun t(j: Joint) = at(template, aspect, j)
            val place = if (portrait) {
                Vec2.mid(t(Joint.LEFT_SHOULDER), t(Joint.RIGHT_SHOULDER)) - neck
            } else {
                // On the same ground as the pose.
                Vec2(
                    (t(Joint.LEFT_HIP).x + t(Joint.RIGHT_HIP).x) / 2f,
                    maxOf(t(Joint.LEFT_ANKLE).y, t(Joint.RIGHT_ANKLE).y) - maxOf(p.getValue(Joint.LEFT_ANKLE).y, p.getValue(Joint.RIGHT_ANKLE).y),
                )
            }
            return Skeleton(
                points = p.mapValues { (_, v) -> ((v + place) * template.unit).let { Vec2(it.x / aspect, it.y) } },
                visibility = p.keys.associateWith { minOf(0.95f, template.visibility[it] ?: 1f) },
            )
        }

        private fun move(vararg joints: Joint) = joints.forEach { have.limbs[it] = Vec2.lerp(have.limbs.getValue(it), want.limbs.getValue(it), STEP) }
        private fun moveHead() = Joint.FACE.forEach { have.head[it] = Vec2.lerp(have.head.getValue(it), want.head.getValue(it), STEP) }
        private fun moveBack() { have.back = Vec2.lerp(have.back, want.back, STEP) }
        private fun turn() {
            have.shoulders = Vec2.lerp(have.shoulders, want.shoulders, STEP)
            have.hips = Vec2.lerp(have.hips, want.hips, STEP)
            moveHead()
        }

        /** Does what [text] says. Returns a complaint when it says up and the pose needs down, or says nothing doable. */
        fun follow(text: String): String? {
            // The first limb is the one to move: "right hand to your left shoulder".
            val (side, limb) = LIMB.find(text)?.groupValues?.drop(1) ?: listOf("", "")
            val arm = if (side == "left") LEFT_ARM else RIGHT_ARM
            val leg = if (side == "left") LEFT_LEG else RIGHT_LEG
            val named: List<Joint> = when {
                "bend" in text || "straighten" in text -> emptyList()
                limb == "elbow" -> arm.take(1)
                limb == "hand" || limb == "arm" -> arm.take(2)
                limb == "knee" -> leg.take(1)
                limb == "foot" -> leg.take(2)
                else -> emptyList()
            }
            fun height() = named.sumOf { have.limbs.getValue(it).y.toDouble() }.toFloat()
            val before = height()
            when {
                "go lower" in text || text == "stand up" || "come up" in text || "lie down" in text || "sit or stand" in text -> {
                    move(*(LEFT_LEG + RIGHT_LEG).toTypedArray())
                    moveBack()
                    if ("lie" in text) turn()
                }
                text == "cross your legs" || "feet" in text -> move(*(LEFT_LEG + RIGHT_LEG).toTypedArray())
                text == "cross your arms" -> move(*(LEFT_ARM + RIGHT_ARM).toTypedArray())
                text == "hold hands" -> move(*(LEFT_ARM + RIGHT_ARM).toTypedArray())
                limb == "elbow" && "bend" in text -> move(arm[1], arm[2])
                limb == "elbow" -> move(arm[0])
                limb == "hand" || limb == "arm" -> move(*arm.toTypedArray())
                limb == "knee" && "bend" !in text -> move(leg[0], leg[1])
                limb == "knee" || limb == "foot" || limb == "leg" -> move(*leg.toTypedArray())
                "camera" in text || "turn" in text || limb == "shoulder" -> turn()
                "head" in text || "look" in text || "chin" in text -> moveHead()
                "lean" in text || "your back" in text -> moveBack()
                else -> return "nobody can follow \"$text\""
            }
            val rise = before - height()
            return when {
                UP.containsMatchIn(text) && rise < -0.02f -> "\"$text\", but it has to go down"
                DOWN.containsMatchIn(text) && named.isNotEmpty() && rise > 0.02f -> "\"$text\", but it has to go up"
                else -> null
            }
        }
    }

    private companion object {
        const val MAX_HINTS_PER_PERSON = 6
        const val STEP = 0.65f

        val LIMB = Regex("(left|right) (hand|arm|elbow|knee|foot|leg|shoulder)")
        val UP = Regex("\\b(raise|lift|higher|up)\\b")
        val DOWN = Regex("\\b(lower|down)\\b")

        val LEFT_ARM = listOf(Joint.LEFT_ELBOW, Joint.LEFT_WRIST, Joint.LEFT_HAND)
        val RIGHT_ARM = listOf(Joint.RIGHT_ELBOW, Joint.RIGHT_WRIST, Joint.RIGHT_HAND)
        val LEFT_LEG = listOf(Joint.LEFT_KNEE, Joint.LEFT_ANKLE, Joint.LEFT_FOOT)
        val RIGHT_LEG = listOf(Joint.RIGHT_KNEE, Joint.RIGHT_ANKLE, Joint.RIGHT_FOOT)
        val MOVING = LEFT_ARM + RIGHT_ARM + LEFT_LEG + RIGHT_LEG
        val PARENT: Map<Joint, Joint> = buildMap {
            for ((root, limb) in listOf(
                Joint.LEFT_SHOULDER to LEFT_ARM, Joint.RIGHT_SHOULDER to RIGHT_ARM,
                Joint.LEFT_HIP to LEFT_LEG, Joint.RIGHT_HIP to RIGHT_LEG,
            )) (listOf(root) + limb).zipWithNext { parent, child -> put(child, parent) }
        }
    }
}
