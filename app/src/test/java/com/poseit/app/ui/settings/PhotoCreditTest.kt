package com.poseit.app.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import com.poseit.app.PoseitApp
import com.poseit.app.data.PosePhoto
import com.poseit.app.data.PosePhotos
import com.poseit.app.ui.theme.PoseitTheme
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the photos' licences ask for (docs/POSE_PHOTOS.md) is in the one credit that every place opens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
class PhotoCreditTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val photos: PosePhotos get() = ApplicationProvider.getApplicationContext<PoseitApp>().container.posePhotos
    private val opened = mutableListOf<String>()
    private val browser = object : UriHandler {
        override fun openUri(uri: String) {
            opened += uri
        }
    }

    @Before fun readInline() { PosePhotos.ioDispatcher = Dispatchers.Unconfined }

    @After fun restore() { PosePhotos.ioDispatcher = Dispatchers.IO }

    private fun row(title: String) = compose.onNode(hasText(title) and hasClickAction()).performScrollTo()
    private fun says(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun everyPhotoHasItsFullCredit() {
        var photo by mutableStateOf<PosePhoto>(photos.all.first())
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides browser) { PoseitTheme { key(photo.poseId) { PhotoCredit(photo, {}) } } }
        }
        for (next in photos.all) {
            photo = next
            compose.waitForIdle()
            for (text in listOf(next.attribution, next.authorForDisplay, next.source, next.licence, next.changesSentence)) {
                assertTrue("${next.poseId}: $text", says(text))
            }
            assertEquals(next.poseId, next.titleRequired, says("Original title"))
            if (next.titleRequired) assertTrue(says(next.titleForDisplay!!))
            row("Source").performClick()
            assertEquals(next.pageUrl, opened.last())
        }
    }

    @Test
    fun theLicenceIsReadInTheSheet_andBackLeadsToTheCredit() {
        val photo = photos.all.first { it.titleRequired }
        var closed = 0
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides browser) { PoseitTheme { PhotoCreditSheet(photo) { closed++ } } }
        }
        row("Licence").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Creative Commons", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("Changes").assertCountEquals(0)
        compose.onNodeWithContentDescription("Open its web page").performClick()
        assertEquals(photo.licenceUrl, opened.last())
        Espresso.pressBack()
        compose.waitForIdle()
        row("Licence").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        row("Source")
        assertEquals(0, closed)
    }
}
