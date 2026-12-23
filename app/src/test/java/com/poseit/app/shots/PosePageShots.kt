package com.poseit.app.shots

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.poseit.app.appContainer
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.ui.detail.NoPose
import com.poseit.app.ui.detail.PoseDetailScreen
import com.poseit.app.ui.detail.PoseDetailUiState
import com.poseit.app.ui.detail.PosePage
import com.poseit.app.ui.library.LibraryFiltering
import com.poseit.app.ui.settings.PhotoCredit
import com.poseit.app.ui.theme.PoseitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

class PosePageShots : Shots() {
    private fun pose(id: String) = BuiltInPoses.byId(id)!!
    private val drawn get() = pose("stand_look_away").copy(id = "mine", name = "Beach idea", source = PoseSource.DRAWN)

    @Composable
    private fun Page(pose: PoseTemplate, favorite: Boolean = false) = PosePage(
        PoseDetailUiState.Ready(pose, favorite, LibraryFiltering.similar(pose, BuiltInPoses.all)),
        photo = app.appContainer.posePhotos.photoFor(pose),
        {}, {}, {}, {}, {}, {},
    )

    private fun scrollTo(text: String) {
        systemBars()
        compose.onNodeWithText(text).performScrollTo()
    }

    private fun toEnd() {
        repeat(3) { compose.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.1f) } }
        compose.waitForIdle()
    }

    private fun toPhoto() {
        systemBars()
        compose.onNodeWithText("See a real photo").performClick()
        compose.waitForIdle()
    }

    @Test fun top() = shot("pose_top", before = { systemBars() }) { Page(pose("walk_hat_hold"), favorite = true) }
    @Test fun topDark() = shot("pose_top", dark = true, before = { systemBars() }) { Page(pose("walk_hat_hold")) }
    @Test fun steps() = shot("pose_steps", before = { scrollTo("Where to put the phone") }) { Page(pose("walk_hat_hold")) }
    @Test fun bottom() = shot("pose_bottom", before = { systemBars(); toEnd() }) { Page(pose("group_jump")) }
    @Test fun bottomDark() = shot("pose_bottom", dark = true, before = { systemBars(); toEnd() }) { Page(pose("selfie_peace")) }

    @Test fun wide() = shot("pose_wide", before = { systemBars() }) { Page(pose("couple_dip")) }
    @Test fun withPhoto() = shot("pose_with_photo", before = { systemBars() }) { Page(pose("sit_one_knee_up")) }
    @Test fun photo() = shot("pose_photo", before = { toPhoto() }) { Page(pose("sit_one_knee_up")) }
    @Test fun photoDark() = shot("pose_photo", dark = true, before = { toPhoto() }) { Page(pose("group_arms_around")) }

    @Test fun flipped() = shot("pose_flipped", before = { systemBars(); compose.onNodeWithContentDescription("Flip left and right").performClick() }) {
        Page(pose("walk_hat_hold"))
    }

    @Test fun ownPose() = shot("pose_own", before = { systemBars() }) { Page(drawn) }
    @Test fun missing() = shot("pose_missing", before = { systemBars() }) { NoPose(loading = false) {} }

    @Test @Config(qualifiers = SMALL) fun small() = shot("pose_small", before = { systemBars() }) { Page(pose("stand_sunglasses")) }
    @Test @Config(qualifiers = SMALL) fun smallPhoto() = shot("pose_small_photo", before = { toPhoto() }) { Page(pose("stand_hand_on_hip")) }
    @Test @Config(qualifiers = SMALL) fun smallDark() = shot("pose_small", dark = true, before = { systemBars() }) { Page(pose("walk_across")) }
    @Test fun menu() {
        shot("pose_menu_behind", before = { systemBars() }) { Page(drawn) }
        compose.onNodeWithContentDescription("More").performClick()
        compose.waitForIdle()
        captureScreen("pose_menu")
    }

    @Test fun largeText() = shot("pose_large", before = { systemBars() }) { LargeText { Page(pose("walk_hat_hold")) } }
    @Test fun largeTextSteps() = shot("pose_large_steps", before = { scrollTo("Where to put the phone") }) { LargeText { Page(pose("walk_hat_hold")) } }

    @Test fun credit() = shot("pose_credit") { PhotoCredit(app.appContainer.posePhotos.photoFor("sit_one_knee_up")!!) {} }

    /** The real screen: a flipped pose goes into the camera flipped, and a similar one opens. */
    @Test
    fun tryFlipped() {
        val tried = mutableListOf<Pair<String, Boolean>>()
        compose.setContent {
            PoseitTheme { PoseDetailScreen("stand_hand_on_hip", {}, {}, { id, mirrored -> tried += id to mirrored }, {}, {}) }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Hand on hip").fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Try this pose") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("Flip left and right").performClick()
        compose.onNode(hasText("Try this pose") and hasClickAction()).performClick()
        assertEquals(listOf("stand_hand_on_hip" to false, "stand_hand_on_hip" to true), tried)
    }

    /** The photo can't be flipped, so while it shows there is no button for it. */
    @Test
    fun flipIsForThePictureOnly() {
        compose.setContent { PoseitTheme { Page(pose("sit_one_knee_up")) } }
        compose.onNodeWithContentDescription("Flip left and right").assertExists()
        compose.onNodeWithText("See a real photo").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Flip left and right").assertDoesNotExist()
    }

    /** Name and button on the first screen, whatever the pose and with a photo or without. */
    @Test
    fun nameAndButtonFit() {
        compose.setContent { PoseitTheme { Page(pose("stand_hand_on_hip")) } }
        systemBars()
        assertTrue(compose.onNodeWithText("Hand on hip").isDisplayed())
        assertTrue(compose.onNodeWithText("Try this pose").isDisplayed())
    }
}
