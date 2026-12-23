package com.poseit.app.ui.camera

import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.poseit.app.PoseitApp
import com.poseit.app.camera.Photographer
import com.poseit.app.data.AppSettings
import com.poseit.app.detect.DetectionResult
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.dsl.pose
import com.poseit.app.pose.library.BuiltInPoses
import com.poseit.app.pose.scene.OverlayTransform
import com.poseit.app.pose.scene.SceneMapping
import com.poseit.app.review.CrashCollector
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.shadows.ShadowTextToSpeech
import java.time.Duration

/** A camera view model that is shown people instead of camera frames, and a clock that is moved by hand. */
abstract class CameraBench {

    @get:Rule
    val crashes = CrashCollector()

    protected val app: PoseitApp = ApplicationProvider.getApplicationContext()
    protected val template = BuiltInPoses.byId("stand_hand_on_hip")!!

    /** Takes the photos in place of the camera; null = the real one, which doesn't work here. */
    protected var photographer: Photographer? = null
    protected val savedState = SavedStateHandle()
    protected val vm by lazy { newViewModel(savedState) }

    init {
        // Other tests of the same process may have changed them.
        runBlocking { app.container.settingsRepository.update { AppSettings() } }
    }

    /** As after the app was stopped behind another one: only what was in the saved state is left. */
    protected fun restarted() = newViewModel(SavedStateHandle(savedState.keys().associateWith { savedState[it] }))

    private fun newViewModel(savedState: SavedStateHandle) = CameraViewModel(
        app, app.container.settingsRepository, app.container.poseRepository, app.container.photoRepository, template.id,
        photographer = photographer, savedState = savedState,
    )

    @After
    fun tearDown() {
        vm.setActive(false)
        crashes.assertNoCrashes()
    }

    private fun detected(s: Skeleton) = Skeleton(s.points, s.points.keys.associateWith { minOf(0.95f, s.visibility[it] ?: 1f) })

    protected val inPose = OverlayTransform(0.15f, 0.08f, 0.6f).let { t -> SceneMapping.templateToScene(template, 0.75f, t).map(::detected) }
    protected val standing = pose("s", "S", PoseCategory.STANDING) { figure(cx = 0.6f, bodyHeight = 0.5f) { } }.figures.map(::detected)

    private var frame = 0L

    /** Runs the clock for [millis], with [people] in view (null = the detector says nothing), one answer every [every] ms. */
    protected fun watch(people: List<Skeleton>?, millis: Long, every: Long = 66) = runBlocking {
        repeat((millis / 66).toInt()) { step ->
            ShadowSystemClock.advanceBy(Duration.ofMillis(66))
            if (people != null && step % (every / 66).toInt() == 0) {
                withContext(vm.pipeline) { vm.onDetection(DetectionResult(people, ++frame * every, 0.75f)) }
            }
            // The ticker of the view model runs in real time.
            Thread.sleep(36)
            ShadowLooper.idleMainLooper()
        }
    }

    protected fun start() {
        repeat(100) {
            ShadowLooper.idleMainLooper()
            if (vm.ui.value.poseLoaded) return@repeat
            Thread.sleep(20)
        }
        assertEquals(template.id, vm.ui.value.pose?.id)
        vm.setActive(true)
    }

    /** Lets the view model finish what it does on other threads. */
    protected fun settle(done: () -> Boolean) {
        repeat(100) {
            ShadowLooper.idleMainLooper()
            if (done()) return
            Thread.sleep(20)
        }
    }

    /** What the phone says aloud. Call it before [start]. */
    protected fun speech(): ShadowTextToSpeech {
        vm.ui.value
        return shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).apply { onInitListener.onInit(TextToSpeech.SUCCESS) }
    }

    protected fun photo(id: Long): Uri = Uri.parse("content://media/external_primary/images/media/$id")
}
