package com.poseit.app.shots

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.Vec2
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.ui.editor.PoseEditorScreen
import com.poseit.app.ui.editor.SkeletonEditing
import com.poseit.app.ui.editor.dragLeftWristUp
import com.poseit.app.ui.editor.editorViewport
import com.poseit.app.ui.editor.framePadding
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
    @Test fun portraitDragging() = shot("editor_portrait_dragging", before = {
        canvas.performTouchInput {
            down(center)
            repeat(6) { moveBy(Offset(0f, -8.dp.toPx())) }
        }
    }) { Editor("port_chin_on_hand") }
    @Test fun hips() = shot("editor_hips", before = {
        canvas.performTouchInput {
            val hip = SkeletonEditing.neutralFigure(0.75f)[Joint.LEFT_HIP]!!
            down(editorViewport(Size(width.toFloat(), height.toFloat()), 0.75f, framePadding()).toPx(Vec2(hip.x * 0.75f, hip.y)))
            repeat(6) { moveBy(Offset(4.dp.toPx(), 6.dp.toPx())) }
        }
    }) { Editor(null) }
    @Test fun group() = shot("editor_group") { Editor("group_arms_around") }

    @Test fun dragging() = shot("editor_dragging", before = { canvas.performTouchInput { dragLeftWristUp() } }) { Editor(null) }

    @Test fun twoPeople() = shot("editor_two_people", before = {
        canvas.performTouchInput { dragLeftWristUp(); up() }
        compose.onNodeWithContentDescription("People").performClick()
        compose.onNodeWithText("Add a person").performClick()
    }) { Editor(null) }

    @Test fun menu() {
        shot("editor_menu_open", before = {
            canvas.performTouchInput { dragLeftWristUp(); up() }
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

    @Composable
    private fun Editor(id: String?) = PoseEditorScreen(id, {}, { _, _ -> })
}
