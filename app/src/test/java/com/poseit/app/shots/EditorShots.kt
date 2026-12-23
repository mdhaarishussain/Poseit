package com.poseit.app.shots

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.ui.editor.PoseEditorScreen
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.robolectric.annotation.Config

/** Drawing and changing a pose. */
class EditorShots : Shots() {

    private val canvas: SemanticsNodeInteraction get() = compose.onNode(hasContentDescription("The person in your pose", substring = true))

    @Test fun new() = shot("editor_new") { Editor(null) }
    @Test fun newDark() = shot("editor_new", dark = true) { Editor(null) }
    @Test @Config(qualifiers = SMALL) fun newSmall() = shot("editor_new_small") { Editor(null) }
    @Test @Config(fontScale = 1.3f) fun newLargeText() = shot("editor_new_large_text") { Editor(null) }

    @Test fun copy() = shot("editor_copy") { Editor("stand_hand_on_hip") }
    @Test fun copyDark() = shot("editor_copy", dark = true) { Editor("walk_jacket_shoulder") }
    @Test fun portrait() = shot("editor_portrait") { Editor("port_chin_on_hand") }
    @Test fun sitting() = shot("editor_sitting") { Editor("sit_ankle_on_knee") }
    @Test fun group() = shot("editor_group") { Editor("group_arms_around") }

    @Test fun dragging() = shot("editor_dragging", before = { canvas.performTouchInput { raiseArm() } }) { Editor(null) }

    @Test fun twoPeople() = shot("editor_two_people", before = {
        canvas.performTouchInput { raiseArm(); up() }
        compose.onNodeWithContentDescription("People").performClick()
        compose.onNodeWithText("Add a person").performClick()
    }) { Editor(null) }

    @Test fun menu() {
        shot("editor_menu_open", before = {
            canvas.performTouchInput { raiseArm(); up() }
        }) { Editor("stand_hand_on_hip") }
        compose.onNodeWithContentDescription("More").performClick()
        compose.waitForIdle()
        captureScreen("editor_menu")
    }

    @Test fun save() = saving("editor_save", "stand_hand_on_hip")
    @Test @Config(qualifiers = SMALL, fontScale = 1.3f) fun saveSmall() = saving("editor_save_small", "stand_hand_on_hip")

    @Test fun saveChanges() {
        val mine = BuiltInPoses.byId("walk_across")!!.copy(id = "mine", name = "Morning walk", source = PoseSource.DRAWN)
        runBlocking { app.container.poseRepository.saveCustom(mine) }
        saving("editor_save_changes", "mine")
    }

    private fun saving(name: String, id: String) {
        shot("${name}_behind") { Editor(id) }
        compose.onNodeWithText("Save").performClick()
        compose.waitForIdle()
        captureScreen(name)
    }

    /** Lifts the left forearm: down on the wrist, up and out, finger still on the glass. */
    private fun TouchInjectionScope.raiseArm() {
        val wrist = Offset(width * 0.673f, height * 0.545f)
        down(wrist)
        for (step in 1..8) moveTo(wrist + Offset(width * 0.02f * step, -height * 0.022f * step))
    }

    @Composable
    private fun Editor(id: String?) = PoseEditorScreen(id, {}, { _, _ -> })
}
