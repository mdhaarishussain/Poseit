package com.poseit.app.review

import android.Manifest
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import com.poseit.app.MainActivity
import com.poseit.app.ui.camera.needsLegacyStoragePermission
import com.poseit.app.ui.gallery.FakeGallery
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Once through the app, on a current Android and on old ones, where a call to something newer would crash. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [26, 28, 35], qualifiers = "w360dp-h800dp-xhdpi")
class AppFlowTest : AppFlow() {

    private val poses get() = app.container.poseRepository

    @Test
    fun fromTheIntroThroughEveryPlaceAndOut() = ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        tap("Choose a pose")
        see("Search poses")
        assertTrue(runBlocking { app.container.settingsRepository.settings.first() }.onboardingDone)

        openPose("Coffee run")
        tap("Save pose|Add Coffee run to favourites")
        waitFor("the favourite") { runBlocking { poses.favorites.first() } == setOf("walk_coffee_run") }

        tap("More")
        tap("Edit a copy")
        see("Drag the dots to change the pose")
        tap("Save")
        tapLast("Save pose")
        waitFor("the copy") { poses.customPoses.value.isNotEmpty() }
        val copy = poses.customPoses.value.single().name
        see("Try this pose")
        see(copy)
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        waitFor("the tabs") { isShown("Saved") || isShown("Close search") }
        if (isShown("Close search")) tap("Close search")
        tap("Saved")
        see("Coffee run")
        tap("My poses")
        see(copy)

        tap("Poses")
        tap("Settings")
        see("Taking photos")
        tap("Take the photo for me")
        waitFor("the setting") { !runBlocking { app.container.settingsRepository.settings.first() }.autoCapture }
        tap("Back")
        see("Search poses")

        var leaving = false
        scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
            leaving = it.isFinishing
        }
        assertTrue("Back on the first tab leaves the app", leaving)
        crashes.assertNoCrashes()
    }

    /** Android 9 and older: seeing the photos of an earlier installation takes one permission, deleting them another. */
    @Test
    @Config(sdk = [26, 28])
    fun oldAndroid_asksToDeleteOnlyWhenSomethingIsDeleted() = ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        val gallery = FakeGallery.install()
        gallery.rows += FakeGallery.Row(1, System.currentTimeMillis())
        tap("Choose a pose")
        tap("Photos")
        tap("Allow access")
        lateinit var activity: MainActivity
        scenario.onActivity { activity = it }
        assertEquals(Manifest.permission.READ_EXTERNAL_STORAGE, answerPermission(activity, grant = true))

        val photo = hasContentDescription("Photo, ", substring = true)
        waitFor("the photo") { compose.onAllNodes(photo).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(photo).onFirst().performClick()
        assertTrue(app.needsLegacyStoragePermission())
        tap("Delete")
        assertFalse("asks for the permission before it asks whether to delete", isShown("Delete this photo?"))
        assertEquals(Manifest.permission.WRITE_EXTERNAL_STORAGE, answerPermission(activity, grant = true))
        see("Delete this photo?")
        tapLast("Delete")
        see("No photos yet")
        crashes.assertNoCrashes()
    }
}
