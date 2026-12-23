package com.poseit.app.review

import android.os.Bundle
import com.poseit.app.AppContainer
import com.poseit.app.MainActivity
import com.poseit.app.PoseitApp
import com.poseit.app.data.AppSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The phone closes the app in the background while one of the user's own poses is open: the activity comes back from its
 * saved state, everything else is new, and the poses are read from the file again while the screen is already there.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "w360dp-h800dp-xhdpi")
class ProcessDeathTest : AppFlow() {

    private fun closedByThePhone(controller: ActivityController<MainActivity>): ActivityController<MainActivity> {
        val state = Bundle()
        controller.saveInstanceState(state).pause().stop().destroy()
        compose.waitForIdle()
        PoseitApp::class.java.getDeclaredField("container").apply { isAccessible = true }.set(app, AppContainer(app))
        return Robolectric.buildActivity(MainActivity::class.java).setup(state)
    }

    @Test
    fun anOwnPoseAndUnsavedChangesToIt_areStillThere() {
        runBlocking { app.container.settingsRepository.update { AppSettings(onboardingDone = true) } }
        var controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            tap("Saved")
            tap("My poses")
            tap("Draw one")
            see("Drag the dots to change the pose")
            tap("Save")
            tapLast("Save pose")
            see("Try this pose")
            val drawn = app.container.poseRepository.customPoses.value.single()

            controller = closedByThePhone(controller)
            see("Try this pose")
            see(drawn.name)

            tap("More")
            tap("Edit")
            see("Drag the dots to change the pose")
            tap("People")
            tap("Add a person")
            controller = closedByThePhone(controller)
            see(drawn.name)
            tap("Save")
            tap("Save changes")
            see("Try this pose")
            val changed = app.container.poseRepository.customPoses.value.single()
            assertEquals(drawn.id, changed.id)
            assertEquals("the second person was lost", 2, changed.personCount)
            crashes.assertNoCrashes()
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
