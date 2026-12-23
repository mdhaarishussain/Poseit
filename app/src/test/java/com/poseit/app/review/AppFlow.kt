package com.poseit.app.review

import android.app.Activity
import android.content.pm.PackageManager
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.poseit.app.PoseitApp
import com.poseit.app.data.AppSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.rules.RuleChain
import org.robolectric.Shadows.shadowOf

/**
 * The real MainActivity, used by the words on its screens like a person would: navigation, view models, stores and files
 * are all the app's own. There is no camera and no body tracking on the JVM; the device lab has those.
 *
 * Several words, as in "Edit|Edit a copy", mean whichever is there.
 */
abstract class AppFlow {

    protected val crashes = CrashCollector()
    protected val compose = createEmptyComposeRule()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(crashes).around(compose)

    protected val app: PoseitApp get() = ApplicationProvider.getApplicationContext()

    /** The stores are made once per process and outlive a test. */
    @Before
    fun freshStores() = runBlocking {
        app.container.settingsRepository.update { AppSettings() }
        app.container.poseRepository.favorites.first().forEach { app.container.poseRepository.toggleFavorite(it) }
    }

    private fun matcher(words: String): SemanticsMatcher =
        words.split('|').map { hasText(it) or hasContentDescription(it) }.reduce { a, b -> a or b }

    protected fun isShown(words: String): Boolean =
        compose.onAllNodes(matcher(words), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    protected fun waitFor(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (true) {
            compose.waitForIdle()
            if (condition()) return
            if (System.currentTimeMillis() > end) throw AssertionError("Waited in vain for $what")
            Thread.sleep(50)
        }
    }

    protected fun see(words: String) = waitFor("\"$words\"") { isShown(words) }

    protected fun gone(words: String) = waitFor("\"$words\" to go away") { !isShown(words) }

    private fun buttons(words: String): SemanticsNodeInteractionCollection = compose.onAllNodes(matcher(words) and hasClickAction())

    protected fun tap(words: String) {
        waitFor("\"$words\" to press") { buttons(words).fetchSemanticsNodes().isNotEmpty() }
        buttons(words).onFirst().performClick()
        compose.waitForIdle()
    }

    /** The lower one of two: the button of a sheet or a question, not the one behind it with the same word. */
    protected fun tapLast(words: String) {
        waitFor("\"$words\" to press") { buttons(words).fetchSemanticsNodes().isNotEmpty() }
        buttons(words).onLast().performClick()
        compose.waitForIdle()
    }

    protected fun openPose(name: String) {
        tap("Search poses")
        waitFor("the search field") { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput(name.lowercase())
        tap(name)
        see("Try this pose")
    }

    /** Answers the question for a permission that a screen just asked, and says which one it was. */
    protected fun answerPermission(activity: Activity, grant: Boolean): String {
        waitFor("a question for a permission") { shadowOf(activity).lastRequestedPermission != null }
        val request = shadowOf(activity).lastRequestedPermission
        val names = request.requestedPermissions
        compose.runOnUiThread {
            if (grant) shadowOf(app).grantPermissions(*names)
            // Android clears this when it answers; calling the callback directly doesn't.
            runCatching { Activity::class.java.getDeclaredField("mHasCurrentPermissionsRequest").apply { isAccessible = true }.setBoolean(activity, false) }
            val answer = if (grant) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
            activity.onRequestPermissionsResult(request.requestCode, names, IntArray(names.size) { answer })
        }
        compose.waitForIdle()
        return names.joinToString()
    }
}
