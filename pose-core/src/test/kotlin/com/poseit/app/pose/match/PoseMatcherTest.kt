package com.poseit.app.pose.match

import com.poseit.app.pose.BodyPart
import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.TestFixtures.ASPECT
import com.poseit.app.pose.TestFixtures.detected
import com.poseit.app.pose.TestFixtures.figure
import com.poseit.app.pose.Vec2
import com.poseit.app.pose.dsl.pose
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.pose.scaledAbout
import com.poseit.app.pose.scene.GuideFit
import com.poseit.app.pose.scene.OverlayTransform
import com.poseit.app.pose.scene.SceneMapping
import com.poseit.app.pose.shifted
import com.poseit.app.pose.torsoCentre
import com.poseit.app.pose.without
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class PoseMatcherTest {

    private val subject = FramingAudience.SUBJECT
    private val photographer = FramingAudience.PHOTOGRAPHER

    /** Makes framing hints reachable even when the pose itself is perfect. */
    private val strict = MatchConfig(perfectScore = 0.99f)

    private fun match(
        template: Skeleton,
        detection: Skeleton,
        audience: FramingAudience = subject,
        config: MatchConfig = MatchConfig(),
    ) = PoseMatcher.match(listOf(template), listOf(detection), ASPECT, audience, config)

    private fun MatchResult.firstPose() = hints.firstOrNull { it.kind == HintKind.POSE }
    private fun MatchResult.firstFraming() = hints.firstOrNull { it.kind == HintKind.FRAMING }
    private fun MatchResult.texts() = hints.map { it.text }

    private fun assertHintInvariants(r: MatchResult) {
        assertTrue("hints never empty", r.hints.isNotEmpty())
        assertTrue("at most 3 hints: ${r.texts()}", r.hints.size <= 3)
        assertTrue("score in 0..1: ${r.score}", r.score in 0f..1f)
        r.hints.zipWithNext { a, b -> assertTrue("sorted by severity: ${r.texts()}", a.severity >= b.severity) }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Scoring
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    fun identicalPoseScoresPerfect() {
        val t = figure {
            facing = 15f
            leftArm(upper = 40f, fore = -50f)
            rightArm(upper = -6f)
            rightLeg(thigh = -12f, shin = -4f)
        }
        val r = match(t, detected(t))
        assertTrue("score ${r.score}", r.score >= 0.95f)
        assertEquals(HintKind.PERFECT, r.hints.first().kind)
        assertEquals("Hold still", r.hints.first().text)
        assertEquals(1, r.hints.size)
        assertEquals(1, r.peopleDetected)
        val fig = r.figures.single()
        assertEquals(0, fig.detectedIndex)
        assertEquals(1f, fig.coverage, 1e-4f)
        BodyPart.entries.forEach { part -> assertTrue("$part ${fig.partScores[part]}", (fig.partScores[part] ?: 0f) > 0.95f) }
        assertTrue(fig.segments.filter { it.required }.all { it.actualAngle != null && it.score > 0.95f })
    }

    @Test
    fun smallJitterStillMatches() {
        val t = figure { leftArm(60f, 100f); rightArm(-20f) }
        val rnd = Random(7)
        val noisy = detected(t).mapPoints { Vec2(it.x + (rnd.nextFloat() - 0.5f) * 0.008f, it.y + (rnd.nextFloat() - 0.5f) * 0.008f) }
        val r = match(t, noisy)
        assertTrue("score ${r.score}", r.score >= 0.9f)
        assertEquals(HintKind.PERFECT, r.hints.first().kind)
    }

    @Test
    fun raisedLeftArmTemplateAsksToRaiseLeftArm() {
        val t = figure { leftArm(upper = 165f, fore = 170f) }
        val d = detected(figure { })
        val r = match(t, d)
        assertHintInvariants(r)
        assertTrue(r.score < MatchThresholds.EASY)
        val top = r.firstPose()
        assertNotNull(top)
        assertEquals("Left arm up and out", top!!.text)
        assertTrue(top.raisesArm)
        assertEquals(BodyPart.LEFT_ARM, top.part)
        assertEquals(top, r.hints.first())
        val fig = r.figures.single()
        assertTrue(fig.partScores.getValue(BodyPart.LEFT_ARM) < 0.2f)
        assertTrue(fig.partScores.getValue(BodyPart.RIGHT_ARM) > 0.95f)

        // The phone says it aloud to the person posing, whoever holds it.
        assertEquals("Left arm up and out", match(t, d, photographer).firstPose()!!.text)
    }

    @Test
    fun loweredArmAndLateralArmHints() {
        // Template arm down, person has it up -> lower.
        val lower = match(figure { }, detected(figure { rightArm(-165f, -170f) }))
        assertEquals("Right arm down", lower.firstPose()!!.text)
        assertFalse(lower.firstPose()!!.raisesArm)
        // Arm should be out to the side; person keeps it by the body -> move it out.
        val out = match(figure { leftArm(50f) }, detected(figure { leftArm(5f) }))
        assertEquals("Left hand out at waist height", out.firstPose()!!.text)
        val closer = match(figure { leftArm(5f) }, detected(figure { leftArm(50f) }), config = strict)
        assertEquals("Left arm down", closer.firstPose()!!.text)
        // Back to the camera: the left arm's outward side is the image LEFT.
        val outBack = match(figure { facing = 180f; leftArm(-50f) }, detected(figure { facing = 180f; leftArm(-5f) }))
        assertEquals("Left hand out at waist height", outBack.firstPose()!!.text)
        // Seen from the side, left and right in the picture are forward and back.
        val forward = match(figure { facing = 90f; leftArm(50f) }, detected(figure { facing = 90f; leftArm(0f) }))
        assertEquals("Left hand in front of you", forward.firstPose()!!.text)
    }

    @Test
    fun aHandIsToldWhereItBelongsNotJustUp() {
        // "Raise your left hand" made people lift it over their head.
        fun top(id: String) = match(SceneMapping.templateToScene(BuiltInPoses.byId(id)!!, ASPECT).single(), detected(figure { })).firstPose()!!.text
        assertEquals("Left hand to your waist", top("stand_hand_on_hip"))
        assertEquals("Left hand to your collar", top("stand_collar_touch"))
        assertEquals("Left hand on your head", top("stand_hand_in_hair"))
        assertEquals("Cross your arms", top("stand_arms_crossed"))
        assertEquals("Left hand to your face", top("port_face_frame"))
        assertEquals("Right hand to your left shoulder", top("port_shoulder_touch"))
    }

    @Test
    fun elbowAndKneeHints() {
        val bend = match(figure { leftArm(upper = 20f, fore = 110f) }, detected(figure { leftArm(upper = 20f, fore = 20f) }))
        assertEquals("Bend your left elbow more", bend.firstPose()!!.text)
        val straighten = match(figure { rightArm(upper = -80f, fore = -80f) }, detected(figure { rightArm(-80f, -170f) }))
        assertEquals("Straighten your right arm", straighten.firstPose()!!.text)

        val lift = match(figure { leftLeg(thigh = 120f, shin = 10f) }, detected(figure { }))
        assertEquals("Lift your left knee", lift.firstPose()!!.text)
        val stepOut = match(figure { rightLeg(thigh = -35f, shin = -35f) }, detected(figure { }))
        assertEquals("Move your right foot out", stepOut.firstPose()!!.text)
        val bendKnee = match(figure { leftLeg(thigh = 35f, shin = -20f) }, detected(figure { leftLeg(10f, 10f) }), config = strict)
        assertEquals("Bend your left knee more", bendKnee.firstPose()!!.text)
        val liftFoot = match(figure { leftLeg(thigh = 10f, shin = 100f) }, detected(figure { leftLeg(10f, 10f) }))
        assertEquals("Left foot up behind you", liftFoot.firstPose()!!.text)
        val straightLeg = match(figure { leftLeg(10f, 10f) }, detected(figure { leftLeg(thigh = 35f, shin = -20f) }), config = strict)
        assertEquals("Straighten your left leg", straightLeg.firstPose()!!.text)

        val cross = match(figure { leftLeg(-14f, -8f); rightLeg(14f, 8f) }, detected(figure { }), config = strict)
        assertEquals("Cross your legs", cross.firstPose()!!.text)
        val sit = match(figure { leftLeg(85f, 5f); rightLeg(80f, 0f) }, detected(figure { }))
        assertEquals("Go lower, like the picture", sit.hints.first().text)
        val rise = match(figure { }, detected(figure { leftLeg(85f, 5f); rightLeg(80f, 0f) }))
        assertEquals("Stand up", rise.hints.first().text)
    }

    @Test
    fun mirroredDetectionScoresClearlyLower() {
        val t = figure {
            leftArm(150f, 160f)
            rightArm(-10f, 30f)
            leftLeg(25f, 10f)
        }
        val same = match(t, detected(t)).score
        val mirrored = match(t, detected(t.mirrored())).score
        assertTrue("same $same", same >= 0.95f)
        assertTrue("mirrored $mirrored vs $same", mirrored < MatchThresholds.EASY && mirrored < same - 0.25f)
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Facing & directions
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    fun backFacingSubjectFlipsLeanDirection() {
        val front = match(figure { torsoLean = 35f }, detected(figure { }))
        assertEquals("Lean to your left", front.firstPose()!!.text)
        assertEquals(BodyPart.TORSO, front.firstPose()!!.part)

        val back = match(figure { facing = 180f; torsoLean = 35f }, detected(figure { facing = 180f }))
        assertEquals("Lean to your right", back.firstPose()!!.text)

        val upright = match(figure { }, detected(figure { torsoLean = -35f }))
        assertEquals("Straighten your back", upright.firstPose()!!.text)
    }

    @Test
    fun backFacingSubjectFlipsStepDirection() {
        val front = figure { }
        val frontResult = match(front, detected(front).shifted(0.25f, 0f), config = strict)
        assertEquals("Move to your right", frontResult.firstFraming()!!.text)

        val back = figure { facing = 180f }
        val backResult = match(back, detected(back).shifted(0.25f, 0f), config = strict)
        assertEquals("Move to your left", backResult.firstFraming()!!.text)
    }

    @Test
    fun facingTheWrongWayAsksToTurn() {
        val r = match(figure { }, detected(figure { facing = 180f }))
        assertHintInvariants(r)
        assertEquals("Turn to face the camera", r.hints.first().text)
        assertTrue("showing the back is no match: ${r.score}", r.score < MatchThresholds.NORMAL)
        val p = match(figure { facing = 180f }, detected(figure { }), photographer)
        assertEquals("Turn around", p.hints.first().text)
    }

    @Test
    fun headTiltAndShoulderHints() {
        // Head and shoulder-line errors are minor, so use a strict config to see their hints.
        val tilt = match(figure { headTilt = 45f }, detected(figure { }), config = strict)
        assertEquals("Tilt your head to your left", tilt.firstPose()!!.text)
        val tiltBackFacing = match(figure { facing = 160f; headYaw = 180f; headTilt = 30f }, detected(figure { facing = 160f; headYaw = 180f }))
        // Back-facing heads have no visible nose, so the head is not compared at all.
        assertTrue(tiltBackFacing.figures.single().segments.none { it.segment == Segment.HEAD && it.required })

        // Positive tilt = image-right shoulder lower = the LEFT shoulder of someone facing the camera.
        val drop = match(figure { shoulderTilt = 35f }, detected(figure { }), config = strict)
        assertEquals("Drop your left shoulder", drop.firstPose()!!.text)
        val dropRight = match(figure { shoulderTilt = -35f }, detected(figure { }), config = strict)
        assertEquals("Drop your right shoulder", dropRight.firstPose()!!.text)
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Visibility
    // ---------------------------------------------------------------------------------------------------------------

    /** Detector extrapolates what is below the edge, with low confidence. */
    private fun cutBelow(s: Skeleton, vararg joints: Joint) = Skeleton(
        points = s.points.mapValues { (j, p) -> if (j in joints) Vec2(p.x, maxOf(p.y, 1.08f)) else p },
        visibility = s.visibility.mapValues { (j, v) -> if (j in joints) 0.2f else v },
    )

    @Test
    fun cutOffFeetAskToStepBack() {
        val t = figure { leftArm(100f, 170f) }
        val d = cutBelow(detected(t), Joint.LEFT_ANKLE, Joint.RIGHT_ANKLE, Joint.LEFT_FOOT, Joint.RIGHT_FOOT)
        val r = match(t, d, config = strict)
        assertHintInvariants(r)
        assertEquals("Step back", r.hints.first().text)
        assertEquals(HintKind.VISIBILITY, r.hints.first().kind)
        assertEquals("Move the phone back", match(t, d, photographer, strict).hints.first().text)
        // In a small room the feet may stay out: that costs something, but the photo is still taken.
        assertTrue("score ${r.score}", r.score in MatchThresholds.STRICT..0.95f)
    }

    @Test
    fun legsThatMakeThePoseMustBeInThePicture() {
        val legs = arrayOf(Joint.LEFT_KNEE, Joint.RIGHT_KNEE, Joint.LEFT_ANKLE, Joint.RIGHT_ANKLE, Joint.LEFT_FOOT, Joint.RIGHT_FOOT)
        val lunge = figure { leftLeg(45f, 10f); leftArm(120f) }
        assertTrue(match(lunge, cutBelow(detected(lunge), *legs)).score < MatchThresholds.NORMAL)
        val standing = figure { leftArm(120f) }
        val upperBody = match(standing, cutBelow(detected(standing), *legs))
        assertTrue("${upperBody.score}", upperBody.score >= MatchThresholds.NORMAL)
    }

    @Test
    fun headOutOfFrame() {
        val t = figure { }
        val d = detected(t).shifted(0f, -0.25f)
        val r = match(t, d)
        assertHintInvariants(r)
        assertEquals("Tilt the phone up", r.hints.first().text)
        assertEquals(HintKind.VISIBILITY, r.hints.first().kind)
        assertTrue("a cut-off head is never a match: ${r.score}", r.score < MatchThresholds.EASY)
        // Head and feet both out: too close.
        assertEquals("Step back", match(t, detected(t).scaledAbout(Vec2(0.5f, 0.5f), 2f)).hints.first().text)
        val offLeft = detected(t).shifted(-0.62f, 0f)
        assertEquals("Turn the phone left", match(t, offLeft, photographer).hints.first().text)
        assertEquals("Move to your left", match(t, offLeft).hints.first().text)
    }

    @Test
    fun someoneStandingWhereTheyShouldSitIsToldToGoLower() {
        // Their head is out of the picture, but only because they still stand.
        val t = figure(top = 0.12f, bodyHeight = 0.95f) { leftLeg(85f, 5f); rightLeg(80f, 0f) }
        val standing = figure(bottom = 0.98f, bodyHeight = 1.15f) { }
        assertTrue(standing.points.getValue(Joint.NOSE).y < 0f)
        assertEquals("Go lower, like the picture", match(t, detected(standing)).hints.first().text)
    }

    @Test
    fun aHandBelowTheEdgeOfAPortraitHasToBeRaised() {
        val t = figure(top = 0.05f, bodyHeight = 1.9f) { leftArm(20f, -160f) }
        val d = detected(figure(top = 0.05f, bodyHeight = 1.9f) { })
        val r = match(t, d)
        assertTrue(d.points.getValue(Joint.LEFT_WRIST).y > 1f)
        assertEquals("Left hand to your shoulder", r.hints.first().text)
        assertTrue(r.score < MatchThresholds.EASY)
    }

    @Test
    fun hiddenJointsCountLessButAreNotMissing() {
        // One arm behind the back: MediaPipe guesses where it is and says so.
        val t = figure { leftArm(100f, 170f); rightArm(-30f, 40f) }
        fun hiding(s: Skeleton) = Skeleton(s.points, s.visibility + mapOf(Joint.RIGHT_ELBOW to 0.2f, Joint.RIGHT_WRIST to 0.15f))
        val right = match(t, hiding(detected(t)))
        assertTrue("score ${right.score}", right.score >= 0.95f)
        assertEquals(1f, right.figures.single().coverage, 1e-4f)
        val wrongSeen = figure { leftArm(100f, 170f); rightArm(-150f, -170f) }
        val seen = match(t, detected(wrongSeen)).score
        val hidden = match(t, hiding(detected(wrongSeen))).score
        assertTrue("$seen < $hidden < 0.95", seen < hidden && hidden < 0.95f)
        assertTrue("one plainly wrong arm fails: $seen", seen < MatchThresholds.NORMAL)
    }

    @Test
    fun justStandingThereIsNoPose() {
        // Only one shin differs from plain standing, so nearly every angle is right.
        val footOnWall = figure { leftLeg(thigh = 30f, shin = -25f) }
        val r = match(footOnWall, detected(figure { }))
        assertTrue("score ${r.score}", r.score < MatchThresholds.EASY)
        assertEquals(BodyPart.LEFT_LEG, r.hints.first().part)
        // Plain standing itself is matched by plain standing.
        assertTrue(match(figure { }, detected(figure { })).score > 0.95f)
    }

    @Test
    fun limbsPointingAtTheCameraAreJudgedByWhereTheyEnd() {
        // Thighs of someone sitting face on: a few centimetres turn the angle by a lot.
        val t = figure { leftLeg(thigh = 50f, shin = 0f, thighLen = 0.25f); rightLeg(thigh = -50f, shin = 0f, thighLen = 0.25f) }
        val d = detected(figure { leftLeg(thigh = 0f, shin = 0f, thighLen = 0.25f); rightLeg(thigh = 0f, shin = 0f, thighLen = 0.25f) })
        assertTrue("score ${match(t, d).score}", match(t, d).score >= 0.9f)
    }

    @Test
    fun anHonestTryMatches() {
        val t = figure { facing = 15f; leftArm(upper = 40f, fore = -50f); rightLeg(thigh = -12f, shin = -4f) }
        val d = detected(figure { facing = 25f; torsoLean = 5f; leftArm(upper = 55f, fore = -35f); rightArm(-18f, -10f); rightLeg(thigh = -2f, shin = -12f) })
        assertTrue("score ${match(t, d).score}", match(t, d).score >= MatchThresholds.STRICT)
    }

    @Test
    fun halfBodyTemplateIgnoresLegs() {
        val t = figure(top = 0.05f, bodyHeight = 1.6f) { leftArm(15f, -20f); rightArm(-10f) }
        assertTrue("template knees below the frame", t.points.getValue(Joint.LEFT_KNEE).y > 1.05f)
        assertTrue("template hips in frame", t.points.getValue(Joint.LEFT_HIP).y < 0.95f)

        val noLegs = detected(t).without(
            Joint.LEFT_KNEE, Joint.RIGHT_KNEE, Joint.LEFT_ANKLE, Joint.RIGHT_ANKLE, Joint.LEFT_FOOT, Joint.RIGHT_FOOT,
        )
        val r = match(t, noLegs)
        assertTrue("score ${r.score}", r.score >= 0.95f)
        assertEquals(HintKind.PERFECT, r.hints.first().kind)
        val segs = r.figures.single().segments.associateBy { it.segment }
        listOf(Segment.LEFT_THIGH, Segment.RIGHT_THIGH, Segment.LEFT_SHIN, Segment.RIGHT_SHIN).forEach {
            assertFalse("$it should not be required", segs[it]?.required ?: false)
        }
        assertTrue(segs.getValue(Segment.LEFT_FOREARM).required)
        assertFalse(BodyPart.LEFT_LEG in r.figures.single().partScores)

        // Legs in odd positions below the frame don't matter either.
        val wildLegs = detected(t).let { s ->
            val moved = mapOf(
                Joint.LEFT_KNEE to Vec2(0.95f, 0.98f), Joint.LEFT_ANKLE to Vec2(1.2f, 1.1f),
                Joint.RIGHT_KNEE to Vec2(0.1f, 1.3f), Joint.RIGHT_ANKLE to Vec2(-0.2f, 1.5f),
            )
            Skeleton(s.points + moved, s.visibility + moved.mapValues { 0.9f })
        }
        val r2 = match(t, wildLegs, config = strict)
        assertTrue(r2.hints.none { it.kind == HintKind.VISIBILITY })
        assertTrue("score ${r2.score}", r2.score >= 0.95f)
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Framing
    // ---------------------------------------------------------------------------------------------------------------

    private val placed = MatchConfig(perfectScore = 1f)

    @Test
    fun aGuideThatWasPlacedByHandHasToBeReached() {
        val t = figure(bodyHeight = 0.6f, bottom = 0.8f) { }
        val right = detected(t).shifted(0.3f, 0f)
        assertEquals("Move to your right", match(t, right, subject, placed).firstFraming()!!.text)
        assertEquals("Turn the phone right", match(t, right, photographer, placed).firstFraming()!!.text)
        val left = detected(t).shifted(-0.3f, 0f)
        assertEquals("Move to your left", match(t, left, subject, placed).firstFraming()!!.text)
        assertEquals("Turn the phone left", match(t, left, photographer, placed).firstFraming()!!.text)
        assertEquals("Tilt the phone up", match(t, detected(t).shifted(0f, -0.15f), photographer, placed).firstFraming()!!.text)
        assertEquals("Tilt the phone down", match(t, detected(t).shifted(0f, 0.17f), subject, placed).firstFraming()!!.text)
        // Within reach nobody is pushed around.
        assertTrue(match(t, detected(t).shifted(0.05f, 0.03f), subject, placed).hints.none { it.kind == HintKind.FRAMING })
    }

    @Test
    fun whereSomeoneStandsDoesNotMatterWhenTheGuideFollows() {
        val template = pose("t", "T", PoseCategory.STANDING) { figure(bodyHeight = 0.8f) { leftArm(100f, 170f) } }
        val person = detected(SceneMapping.templateToScene(template, ASPECT, OverlayTransform(0.2f, 0.12f, 0.6f)).single())
        val fit = requireNotNull(GuideFit.fit(template, false, listOf(person), ASPECT))
        val guide = GuideContext(fit.scale, SceneMapping.jointsInFrame(template))
        val r = PoseMatcher.match(SceneMapping.templateToScene(template, ASPECT, fit), listOf(person), ASPECT, guide = guide, config = placed)
        assertTrue("score ${r.score}", r.score >= 0.95f)
        assertTrue(r.texts().toString(), r.hints.none { it.kind == HintKind.FRAMING })

        // A person who is tiny in the picture is asked to come closer all the same.
        val far = detected(SceneMapping.templateToScene(template, ASPECT, OverlayTransform(scale = 0.42f)).single())
        val farFit = requireNotNull(GuideFit.fit(template, false, listOf(far), ASPECT))
        val farResult = PoseMatcher.match(SceneMapping.templateToScene(template, ASPECT, farFit), listOf(far), ASPECT, guide = GuideContext(farFit.scale, guide.shown), config = placed)
        assertEquals("Come closer", farResult.hints.first().text)
    }

    @Test
    fun theLegsOfAPortraitAreNotAskedForWhenThePersonStandsFurtherAway() {
        val portrait = pose("p", "P", PoseCategory.PORTRAIT) { figure(top = 0.05f, bodyHeight = 1.7f) { leftArm(20f, -160f) } }
        // The whole body is in view, sitting: only the part the portrait shows is compared.
        val person = detected(figure(top = 0.1f, bodyHeight = 0.9f) { leftArm(20f, -160f); leftLeg(85f, 5f); rightLeg(-85f, -5f) })
        val fit = requireNotNull(GuideFit.fit(portrait, false, listOf(person), ASPECT))
        val r = PoseMatcher.match(SceneMapping.templateToScene(portrait, ASPECT, fit), listOf(person), ASPECT, guide = GuideContext(fit.scale, SceneMapping.jointsInFrame(portrait)))
        assertEquals(HintKind.PERFECT, r.hints.first().kind)
    }

    @Test
    fun personNumbersFollowTheMirroredView() {
        // Person 2 (right in the scene) keeps the arm down. On a mirrored (front-camera) preview that figure is drawn
        // on the LEFT of the screen, so it is the left person there.
        val (a, b) = SceneMapping.templateToScene(couple, ASPECT)
        val bWrong = detected(figure(cx = 0.72f, bodyHeight = 0.6f) { facing = -20f })
        val plain = PoseMatcher.match(listOf(a, b), listOf(detected(a), bWrong), ASPECT)
        assertEquals("Right person: right arm up and out", plain.firstPose()!!.text)
        val mirrored = PoseMatcher.match(listOf(a, b), listOf(detected(a), bWrong), ASPECT, mirroredView = true)
        assertEquals("Left person: right arm up and out", mirrored.firstPose()!!.text)
        assertEquals(1, mirrored.firstPose()!!.figureIndex)
    }

    @Test
    fun sizeHints() {
        val t = figure(bottom = 0.8f, bodyHeight = 0.6f) { }
        val centre = t.torsoCentre()
        val small = detected(t).scaledAbout(centre, 0.45f)
        assertEquals("Come closer", match(t, small, subject, placed).firstFraming()!!.text)
        assertEquals("Move the phone closer", match(t, small, photographer, placed).firstFraming()!!.text)
        // Half the size and up is fine: the guide is only a help.
        for (factor in listOf(0.6f, 1.3f)) {
            assertTrue(match(t, detected(t).scaledAbout(centre, factor), subject, placed).hints.none { it.kind == HintKind.FRAMING })
        }
        val portrait = figure(top = 0.3f, bodyHeight = 0.5f) { }
        val big = detected(portrait).scaledAbout(portrait.points.getValue(Joint.NOSE), 2.0f)
        assertEquals("Step back", match(portrait, big, subject, placed).hints.first().text)
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Multi-person
    // ---------------------------------------------------------------------------------------------------------------

    private val couple = pose("couple", "Couple", PoseCategory.COUPLE) {
        figure(cx = 0.28f, bodyHeight = 0.6f) { facing = 20f; leftArm(150f, 160f) }
        figure(cx = 0.72f, bodyHeight = 0.6f) { facing = -20f; rightArm(-160f, -170f) }
    }

    @Test
    fun twoPersonAssignmentHandlesSwappedDetectionOrder() {
        val (a, b) = SceneMapping.templateToScene(couple, ASPECT)
        val r = PoseMatcher.match(listOf(a, b), listOf(detected(b), detected(a)), ASPECT)
        assertEquals(1, r.figures[0].detectedIndex)
        assertEquals(0, r.figures[1].detectedIndex)
        assertTrue("score ${r.score}", r.score >= 0.95f)
        assertEquals(2, r.peopleDetected)
        assertEquals(HintKind.PERFECT, r.hints.first().kind)
    }

    @Test
    fun identicalFiguresAreAssignedByPosition() {
        val twins = pose("twins", "Twins", PoseCategory.GROUP) {
            figure(cx = 0.25f, bodyHeight = 0.5f) { }
            figure(cx = 0.75f, bodyHeight = 0.5f) { }
        }
        val (a, b) = SceneMapping.templateToScene(twins, ASPECT)
        val r = PoseMatcher.match(listOf(a, b), listOf(detected(b), detected(a)), ASPECT)
        assertEquals(listOf(1, 0), r.figures.map { it.detectedIndex })
    }

    @Test
    fun missingPersonAndPersonPrefix() {
        val (a, b) = SceneMapping.templateToScene(couple, ASPECT)
        val one = PoseMatcher.match(listOf(a, b), listOf(detected(a)), ASPECT)
        assertHintInvariants(one)
        assertEquals(HintKind.MISSING_PERSON, one.hints.first().kind)
        assertEquals("Get both in the picture", one.hints.first().text)
        assertEquals(0.5f, one.score, 0.05f)
        assertNull(one.figures[1].detectedIndex)
        assertEquals(0f, one.figures[1].score)
        val oneP = PoseMatcher.match(listOf(a, b), listOf(detected(a)), ASPECT, photographer)
        assertEquals("Get both in the picture", oneP.hints.first().text)
        // Even a very lenient strictness never calls it perfect while someone is missing.
        val lenient = PoseMatcher.match(listOf(a, b), listOf(detected(a)), ASPECT, config = MatchConfig(perfectScore = 0.3f))
        assertEquals(HintKind.MISSING_PERSON, lenient.hints.first().kind)

        // Person 2 (right in the template) keeps the arm down.
        val bWrong = detected(figure(cx = 0.72f, bodyHeight = 0.6f) { facing = -20f })
        val r = PoseMatcher.match(listOf(a, b), listOf(detected(a), bWrong), ASPECT)
        val top = r.firstPose()!!
        assertEquals("Right person: right arm up and out", top.text)
        assertEquals(1, top.figureIndex)
        assertEquals("Right person, right arm up and out", top.speech)
        val rp = PoseMatcher.match(listOf(a, b), listOf(detected(a), bWrong), ASPECT, photographer)
        assertEquals("Right person: right arm up and out", rp.firstPose()!!.text)
    }

    @Test
    fun aTightHugMayBeSeenAsOnePerson() {
        // MediaPipe regularly reports two people this close as one body, so the second one can't be asked for.
        val hug = pose("hug", "Hug", PoseCategory.COUPLE) {
            figure(cx = 0.46f, bodyHeight = 0.7f) { leftArm(40f, -60f) }
            figure(cx = 0.56f, bodyHeight = 0.66f) { rightArm(-40f, 60f) }
        }
        val (a, b) = SceneMapping.templateToScene(hug, ASPECT)
        val r = PoseMatcher.match(listOf(a, b), listOf(detected(a)), ASPECT)
        assertEquals(HintKind.PERFECT, r.hints.first().kind)
        assertTrue(r.figures[1].detectedIndex == null)
        // Somebody alone who doesn't do either pose still isn't a match.
        assertTrue(PoseMatcher.match(listOf(a, b), listOf(detected(figure(cx = 0.5f, bodyHeight = 0.7f) { })), ASPECT).score < MatchThresholds.EASY)
    }

    @Test
    fun extraPeopleAreIgnored() {
        val t = figure(cx = 0.3f, bodyHeight = 0.6f) { leftArm(120f) }
        val stranger = detected(figure(cx = 0.8f, bodyHeight = 0.5f) { })
        val r = PoseMatcher.match(listOf(t), listOf(stranger, detected(t)), ASPECT)
        assertEquals(1, r.figures.single().detectedIndex)
        assertTrue(r.score >= 0.95f)
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Robustness
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    fun nobodyDetected() {
        val t = figure { }
        val r = PoseMatcher.match(listOf(t), emptyList(), ASPECT)
        assertEquals(0f, r.score)
        assertEquals(0, r.peopleDetected)
        assertEquals(listOf("Step into the picture"), r.texts())
        assertEquals(HintKind.NO_PERSON, r.hints.single().kind)
        assertNull(r.figures.single().detectedIndex)
        assertTrue(r.figures.single().segments.isNotEmpty())

        val p = PoseMatcher.match(listOf(t), emptyList(), ASPECT, photographer)
        assertEquals(listOf("Point the phone at them"), p.texts())

        // A "person" with nothing confidently visible counts as nobody.
        val ghost = Skeleton(t.points, t.points.keys.associateWith { 0.1f })
        val g = PoseMatcher.match(listOf(t), listOf(ghost), ASPECT)
        assertEquals(HintKind.NO_PERSON, g.hints.single().kind)
        assertEquals(0, g.peopleDetected)
    }

    @Test
    fun neverThrowsOnBadInput() {
        val t = figure { }
        val nan = Skeleton(t.points.mapValues { (j, p) -> if (j == Joint.LEFT_ELBOW) Vec2(Float.NaN, p.y) else p },
            t.points.keys.associateWith { if (it == Joint.NOSE) Float.NaN else 0.9f })
        val inf = t.mapPoints { Vec2(Float.POSITIVE_INFINITY, it.y) }
        val cases = listOf(
            PoseMatcher.match(emptyList(), emptyList(), ASPECT),
            PoseMatcher.match(emptyList(), listOf(detected(t)), ASPECT),
            PoseMatcher.match(listOf(t), listOf(nan), ASPECT),
            PoseMatcher.match(listOf(t), listOf(inf), ASPECT),
            PoseMatcher.match(listOf(t), listOf(Skeleton(emptyMap())), ASPECT),
            PoseMatcher.match(listOf(Skeleton(emptyMap())), listOf(detected(t)), ASPECT),
            PoseMatcher.match(listOf(nan), listOf(detected(t)), Float.NaN),
            PoseMatcher.match(listOf(t), listOf(detected(t)), -1f),
            PoseMatcher.match(listOf(t), listOf(detected(t)), ASPECT, config = MatchConfig(Float.NaN, Float.NaN)),
            PoseMatcher.match(List(5) { t }, List(6) { detected(t) }, ASPECT),
            PoseMatcher.match(List(8) { t }, List(7) { detected(t) }, ASPECT),
        )
        cases.forEach(::assertHintInvariants)
        assertEquals(0f, cases[0].score)
        assertEquals("Pick a pose to start", cases[1].hints.single().text)
        assertTrue(cases[2].score.isFinite())
    }

    @Test
    fun randomPosesKeepInvariants() {
        val rnd = Random(1234)
        fun angle(range: Float) = (rnd.nextFloat() * 2f - 1f) * range
        repeat(60) {
            val t = figure(cx = 0.35f + rnd.nextFloat() * 0.3f) {
                facing = angle(180f); torsoLean = angle(30f)
                leftArm(angle(180f), angle(180f)); rightArm(angle(180f), angle(180f))
                leftLeg(angle(60f), angle(60f)); rightLeg(angle(60f), angle(60f))
            }
            val d = figure(cx = 0.35f + rnd.nextFloat() * 0.3f, bodyHeight = 0.5f + rnd.nextFloat() * 0.5f) {
                facing = angle(180f); headTilt = angle(30f)
                leftArm(angle(180f), angle(180f)); rightArm(angle(180f), angle(180f))
                leftLeg(angle(60f), angle(60f))
            }
            for (audience in FramingAudience.entries) {
                val r = PoseMatcher.match(listOf(t), listOf(detected(d)), ASPECT, audience)
                assertHintInvariants(r)
                r.figures.single().partScores.values.forEach { assertTrue(it in 0f..1f) }
            }
        }
    }

    @Test
    fun sidesAreThePersonsOwn() {
        assertEquals("left", Phrasing.subjectSide(towardImageRight = true, facing = Facing.FRONT))
        assertEquals("right", Phrasing.subjectSide(towardImageRight = true, facing = Facing.BACK))
        assertEquals("right", Phrasing.subjectSide(towardImageRight = false, facing = Facing.UNKNOWN))
    }
}
