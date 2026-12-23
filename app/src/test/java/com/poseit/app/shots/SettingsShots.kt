package com.poseit.app.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.poseit.app.data.GuideStyle
import com.poseit.app.ui.settings.CreditsScreen
import com.poseit.app.ui.settings.GuidePreview
import com.poseit.app.ui.settings.SettingsScreen
import org.junit.Test
import org.robolectric.annotation.Config

/** Settings, and the credits with a photo's sheet and a licence. */
@OptIn(ExperimentalRoborazziApi::class)
class SettingsShots : Shots() {

    @Composable
    private fun LargeText(content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.3f), content = content)

    private fun waitForText(text: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
        // The guide's example picture is decoded on another thread.
        Thread.sleep(300)
        compose.waitForIdle()
    }

    private fun settings(name: String, dark: Boolean = false, content: @Composable () -> Unit = { SettingsScreen({}, {}, {}) }) =
        shot(name, dark, before = { waitForText("Taking photos") }, content = content)

    @Test fun settings() = settings("settings")
    @Test fun settingsDark() = settings("settings", dark = true)

    /** Everything at once, taller than any phone. */
    @Test @Config(qualifiers = "w360dp-h2000dp-xhdpi") fun settingsAll() = settings("settings_all")
    @Test @Config(qualifiers = "w360dp-h2000dp-xhdpi") fun settingsAllDark() = settings("settings_all", dark = true)

    @Test
    @Config(qualifiers = "w360dp-h2300dp-xhdpi")
    fun settingsAllLargeText() = settings("settings_all_large_text") { LargeText { SettingsScreen({}, {}, {}) } }

    /** The guide's example, one picture per choice. */
    @Test
    @Config(qualifiers = "w360dp-h400dp-xhdpi")
    fun guides() = shot("settings_guides", before = {
        Thread.sleep(500)
        compose.waitForIdle()
    }) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) { GuideStyle.entries.forEach { GuidePreview(it) } }
    }

    @Test @Config(qualifiers = SMALL) fun settingsSmall() = settings("settings_small")

    private fun credits(name: String, dark: Boolean = false, content: @Composable () -> Unit = { CreditsScreen({}) }) =
        shot(name, dark, before = { waitForText("Made for Poseit") }, content = content)

    @Test
    fun credits() {
        credits("credits")
        compose.onNodeWithContentDescription("Photo of a person in the Hand on hip pose").performClick()
        waitForText("Changes")
        compose.mainClock.advanceTimeBy(1_000)
        captureScreenRoboImage("build/screenshots/credits_photo.png")
    }

    @Test
    fun creditsDark() {
        credits("credits", dark = true)
        compose.onNodeWithContentDescription("Photo of a person in the Hand on hip pose").performClick()
        waitForText("Changes")
        compose.mainClock.advanceTimeBy(1_000)
        captureScreenRoboImage("build/screenshots/credits_photo_dark.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h2600dp-xhdpi")
    fun creditsAll() {
        credits("credits_all")
        compose.onNodeWithText("Rydale", substring = true).performClick()
        waitForText("Original title")
        compose.mainClock.advanceTimeBy(1_000)
        captureScreenRoboImage("build/screenshots/credits_photo_commons.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h3000dp-xhdpi")
    fun creditsAllLargeText() = credits("credits_all_large_text") { LargeText { CreditsScreen({}) } }

    @Test
    @Config(qualifiers = "w360dp-h2600dp-xhdpi")
    fun licence() = shot("credits_licence", before = {
        waitForText("Made for Poseit")
        compose.onNodeWithText("Material Symbols").performClick()
        waitForText("Grant of Copyright License")
    }) { CreditsScreen({}) }
}
