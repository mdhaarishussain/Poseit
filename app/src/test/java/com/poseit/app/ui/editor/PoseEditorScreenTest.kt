package com.poseit.app.ui.editor

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.poseit.app.PoseitApp
import com.poseit.app.pose.Joint
import com.poseit.app.pose.Vec2
import com.poseit.app.ui.theme.PoseitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The editor as a finger meets it: drag, take back, leave, save. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
class PoseEditorScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val hint = "Drag the dots to change the pose"
    private var left = 0
    private val saved = mutableListOf<String>()

    private fun open(poseId: String? = null) = compose.setContent {
        PoseitTheme { PoseEditorScreen(poseId, onBack = { left++ }, onSaved = { _, message -> saved += message }) }
    }

    /** Drags the left wrist of someone standing upwards. */
    private fun dragWrist() {
        val standing = SkeletonEditing.neutralFigure(3f / 4f)
        compose.onNode(hasContentDescription("The person in your pose", substring = true)).performTouchInput {
            val viewport = editorViewport(Size(width.toFloat(), height.toFloat()), 3f / 4f, Size(16.dp.toPx(), 8.dp.toPx()), 1f, Offset.Zero)
            val wrist = viewport.toPx(standing[Joint.LEFT_WRIST]!!.let { Vec2(it.x * 3f / 4f, it.y) })
            down(wrist)
            repeat(6) { moveBy(Offset(10f, -20f)) }
            compose.onNodeWithText("Left wrist").assertExists()
            up()
        }
        compose.waitForIdle()
    }

    @Test
    fun aDrag_canBeTakenBack_andEndsTheHint() {
        open()
        compose.onNodeWithText(hint).assertExists()
        compose.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        dragWrist()
        compose.onNodeWithText(hint).assertDoesNotExist()
        compose.onNodeWithText("Left wrist").assertDoesNotExist()
        compose.onNodeWithContentDescription("Undo").assertIsEnabled().performClick()
        compose.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Redo").assertIsEnabled()
    }

    @Test
    fun leaving_asksOnlyWhenSomethingChanged() {
        open()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, left)
        dragWrist()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals("asks first", 1, left)
        compose.onNodeWithText("Stay").performClick()
        compose.onNodeWithText("Leave without saving?").assertDoesNotExist()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Leave").performClick()
        assertEquals(2, left)
    }

    @Test
    fun people_areAddedUpToFourAndRemoved() {
        open()
        fun people(item: String) {
            compose.onNodeWithContentDescription("People").performClick()
            compose.onNodeWithText(item).performClick()
            compose.waitForIdle()
        }
        repeat(3) { people("Add a person") }
        compose.onNodeWithText("Tap a person to change them").assertExists()
        compose.onNodeWithContentDescription("People").performClick()
        compose.onNodeWithText("Add a person").assertIsNotEnabled()
        compose.onNodeWithText("Remove this person").performClick()
        repeat(2) { people("Remove this person") }
        compose.onNodeWithContentDescription("People").performClick()
        compose.onNodeWithText("Remove this person").assertIsNotEnabled()
    }

    @Test
    fun aDrawnPose_isSavedUnderItsName() {
        open()
        dragWrist()
        compose.onNodeWithText("Save").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Wave")
        compose.onNode(hasText("Save pose") and hasClickAction()).performClick()
        val repository = ApplicationProvider.getApplicationContext<PoseitApp>().container.poseRepository
        compose.waitUntil(10_000) { saved.isNotEmpty() }
        assertEquals(listOf("Pose saved"), saved)
        assertTrue(repository.customPoses.value.any { it.name == "Wave" })
    }
}
