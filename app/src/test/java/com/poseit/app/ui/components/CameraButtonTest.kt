package com.poseit.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.poseit.app.ui.theme.PoseitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
class CameraButtonTest {
    @get:Rule
    val compose = createComposeRule()

    /** Screen readers say "Camera" once, whether the button shows the word (at the top of the list) or only its icon. */
    @Test
    fun hasOneLabel_wideAndShrunk() {
        compose.setContent {
            PoseitTheme {
                Column {
                    val grid = rememberLazyGridState()
                    LazyVerticalGrid(GridCells.Fixed(2), Modifier.height(300.dp), grid) { items(40) { Box(Modifier.size(100.dp)) } }
                    CameraButton(grid, {})
                }
            }
        }
        val button = compose.onNode(hasClickAction())
        fun spoken() = button.fetchSemanticsNode().config.let {
            it.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + it.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text }
        }
        val wide = button.getUnclippedBoundsInRoot().width
        assertEquals(listOf("Camera"), spoken())
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() }
        compose.waitForIdle()
        assertTrue("shrinks while scrolling down", button.getUnclippedBoundsInRoot().width < wide)
        assertEquals(listOf("Camera"), spoken())
        repeat(2) { compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeDown() } }
        compose.waitForIdle()
        assertEquals(wide, button.getUnclippedBoundsInRoot().width)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun isOnlyAnIcon_onAShortPhone() {
        compose.setContent { PoseitTheme { CameraButton(rememberLazyGridState(), {}) } }
        assertEquals(56.dp, compose.onNode(hasClickAction()).getUnclippedBoundsInRoot().width)
    }
}
