package com.poseit.app.data

import androidx.test.core.app.ApplicationProvider
import com.poseit.app.PoseitApp
import com.poseit.app.pose.PoseSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Someone installs this version over 1.2.0. The files in resources/from_1.2.0 were written by the released 1.2.0 itself
 * on a phone (tools/device-lab, scenario `upgrade`; the pose from a photo comes from `upgrade-photo`).
 *
 * One test, on an Android version no other test uses: the stores are made once per process and keep their first folder.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UpdateFrom120Test {

    @Test
    fun ownPosesFavouritesAndSettingsAreStillThere() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<PoseitApp>()
        put("custom_poses.json", app.filesDir)
        put("settings.preferences_pb", File(app.filesDir, "datastore"))
        put("library.preferences_pb", File(app.filesDir, "datastore"))

        val poses = PoseRepository(app)
        val own = withTimeout(10_000) { poses.customPoses.first { it.isNotEmpty() } }.associateBy { it.name }
        assertEquals(setOf("Hello there", "My hip", "From my photo"), own.keys)
        assertEquals(PoseSource.DRAWN, own.getValue("Hello there").source)
        assertEquals(2, own.getValue("My hip").personCount)
        assertEquals(PoseSource.FROM_PHOTO, own.getValue("From my photo").source)
        assertTrue(own.getValue("From my photo").referenceImage.orEmpty().endsWith(".jpg"))
        assertTrue(own.values.all { pose -> pose.figures.all { it.points.size >= 12 } })

        assertEquals(setOf("Hand on hip", "Star jump"), poses.favoritePoses.first().map { it.name }.toSet())

        val settings = SettingsRepository(app)
        val kept = settings.settings.first()
        assertTrue("the introduction would come again", kept.onboardingDone)
        assertEquals(5, kept.countdownSeconds)
        assertEquals(GridType.GOLDEN, kept.grid)
        assertEquals(false, kept.voiceGuidance)
        // 1.2.0 had a slider (95 % here) and a stick figure in their place: these start afresh.
        assertEquals(Strictness.NORMAL, kept.strictness)
        assertEquals(GuideStyle.OUTLINE, kept.guide)

        settings.update { it.copy(strictness = Strictness.STRICT) }
        assertEquals(kept.copy(strictness = Strictness.STRICT), settings.settings.first())
    }

    private fun put(name: String, folder: File) {
        folder.mkdirs()
        File(folder, name).writeBytes(checkNotNull(javaClass.getResourceAsStream("/from_1.2.0/$name")) { name }.readBytes())
    }
}
