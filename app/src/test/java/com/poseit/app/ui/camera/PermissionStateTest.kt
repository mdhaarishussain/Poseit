package com.poseit.app.ui.camera

import android.Manifest
import androidx.activity.ComponentActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PermissionStateTest {

    private val permission = Manifest.permission.CAMERA
    private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()

    private fun visit() = PermissionState(activity, permission).apply { refresh() }

    /** The system's answer to "may the app explain and ask again". */
    private fun canAskAgain(value: Boolean) = shadowOf(activity.packageManager).setShouldShowRequestPermissionRationale(permission, value)

    private fun answer(state: PermissionState, yes: Boolean) {
        if (yes) shadowOf(activity.application).grantPermissions(permission) else shadowOf(activity.application).denyPermissions(permission)
        state.onResult(yes)
    }

    @Test
    fun `allowed only this time is asked again, not called switched off`() {
        canAskAgain(false)
        answer(visit(), yes = true)
        assertTrue(visit().granted)
        shadowOf(activity.application).denyPermissions(permission) // the one time is over
        visit().run {
            assertFalse(granted)
            assertFalse(askedBefore)
            assertFalse(deniedForGood)
        }
    }

    @Test
    fun `two refusals are for good, until it is allowed in the settings`() {
        canAskAgain(true)
        val first = visit()
        answer(first, yes = false)
        assertTrue(first.askedBefore)
        assertFalse(first.deniedForGood)
        canAskAgain(false)
        answer(first, yes = false)
        assertTrue(first.deniedForGood)
        assertTrue(visit().deniedForGood)
        shadowOf(activity.application).grantPermissions(permission)
        assertTrue(visit().granted)
        assertFalse(visit().askedBefore)
    }

    @Test
    fun `a question closed without an answer can be asked again`() {
        canAskAgain(false)
        val state = visit()
        answer(state, yes = false)
        assertFalse(state.deniedForGood)
        assertFalse(visit().askedBefore)
        // The system doesn't show it at all: only the settings help.
        answer(state, yes = false)
        assertTrue(state.deniedForGood)
    }
}
