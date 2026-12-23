package com.poseit.app.shots

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.unit.Density
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.map.Mapper
import coil3.request.ImageResult
import coil3.request.Options
import coil3.request.crossfade
import coil3.toUri
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.poseit.app.ui.components.MainNavBar
import com.poseit.app.ui.components.MainTab
import com.poseit.app.ui.gallery.FakeGallery
import com.poseit.app.ui.gallery.GalleryScreen
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.util.Calendar

/** The Photos tab and the viewer, with Poseit's own pictures standing in for photos. */
@OptIn(ExperimentalRoborazziApi::class)
class PhotosShots : Shots() {

    private lateinit var gallery: FakeGallery

    @OptIn(DelicateCoilApi::class)
    @Before
    fun fillGallery() {
        gallery = FakeGallery.install()
        val loader = ImageLoader.Builder(app).coroutineContext(Dispatchers.Unconfined).components {
            add(object : Mapper<android.net.Uri, coil3.Uri> {
                override fun map(data: android.net.Uri, options: Options): coil3.Uri? {
                    if (data.authority != "media") return null
                    val row = gallery.rows.first { it.id == data.lastPathSegment?.toLong() }
                    return "file:///android_asset/pose_samples/${row.picture}.webp".toUri()
                }
            })
            // A picture fades in on a real phone; here it would be caught before it starts.
            add(object : Interceptor {
                override suspend fun intercept(chain: Interceptor.Chain): ImageResult =
                    chain.withRequest(chain.request.newBuilder().crossfade(false).build()).proceed()
            })
        }
        SingletonImageLoader.setUnsafe(loader.build())
    }

    /** [days] ago to the pictures taken then, a few minutes apart. */
    private fun photos(vararg days: Pair<Int, List<String>>) {
        for ((ago, pictures) in days) {
            val start = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -ago)
                set(Calendar.HOUR_OF_DAY, if (ago == 0) 0 else 17)
                set(Calendar.MINUTE, 40)
            }.timeInMillis
            pictures.forEachIndexed { i, picture -> gallery.rows += FakeGallery.Row(gallery.rows.size + 1L, start - i * 60_000L, picture) }
        }
    }

    private fun aWeek() = photos(
        0 to listOf("stand_hand_on_hip", "stand_hand_in_hair", "walk_twirl", "fun_victory"),
        1 to listOf("couple_side_hug", "couple_back_hug", "couple_walk_hands", "couple_walk_toward", "couple_sit_lean", "couple_forehead_touch"),
        4 to listOf("walk_hat_hold", "walk_coffee_run"),
        30 to listOf("port_chin_rest", "port_face_frame", "port_dreamy_gaze", "group_jump", "group_walk_line", "group_v_formation", "lean_railing_forward"),
    )

    @Composable
    private fun Tab(fontScale: Float = 1f) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            GalleryScreen({}, bottomBar = { MainNavBar(MainTab.PHOTOS) {} })
        }
    }

    private fun waitForPhotos() {
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Photo,", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun firstPhoto() = compose.onAllNodesWithContentDescription("Photo,", substring = true)[0]

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        runCatching { compose.onNodeWithText(text).fetchSemanticsNode() }.isSuccess
    }

    @Test fun tab() { aWeek(); shot("photos_tab", before = ::waitForPhotos) { Tab() } }
    @Test fun tabDark() { aWeek(); shot("photos_tab", dark = true, before = ::waitForPhotos) { Tab() } }

    @Test
    fun scrolled() {
        aWeek()
        shot("photos_scrolled", before = {
            waitForPhotos()
            compose.onNode(hasScrollToIndexAction()).performTouchInput { swipe(center, center.copy(y = center.y - 500f), durationMillis = 800) }
        }) { Tab() }
    }

    @Test
    @Config(qualifiers = SMALL)
    fun fromTheCameraOnASmallPhone() {
        aWeek()
        shot("photos_from_camera_small", before = ::waitForPhotos) { GalleryScreen({}, onBack = {}) }
    }

    private fun pickThree() {
        waitForPhotos()
        firstPhoto().performTouchInput { longClick() }
        compose.waitForIdle()
        for (i in listOf(1, 5)) compose.onAllNodesWithContentDescription("Photo,", substring = true)[i].performClick()
    }

    @Test fun picking() { aWeek(); shot("photos_picking", before = ::pickThree) { Tab() } }
    @Test fun pickingDark() { aWeek(); shot("photos_picking", dark = true, before = ::pickThree) { Tab() } }
    @Test fun pickingLargeText() { aWeek(); shot("photos_picking_large_text", before = ::pickThree) { Tab(fontScale = 1.3f) } }

    @Test
    fun deleteAsksOnceThenOffersUndo() {
        aWeek()
        shot("photos_undo", before = {
            pickThree()
            compose.onNodeWithContentDescription("Delete").performClick()
            waitForText("Delete 3 photos?")
            captureScreenRoboImage("build/screenshots/photos_delete_dialog.png")
            compose.onNodeWithText("Delete").performClick()
            waitForText("Undo")
            compose.mainClock.advanceTimeBy(500)
        }) { Tab() }
    }

    @Test fun empty() = shot("photos_empty", before = { waitForText("No photos yet") }) { Tab() }
    @Test fun emptyDark() = shot("photos_empty", dark = true, before = { waitForText("No photos yet") }) { Tab() }

    @Test
    @Config(qualifiers = SMALL)
    fun emptySmallLargeText() = shot("photos_empty_small_large_text", before = { waitForText("No photos yet") }) { Tab(fontScale = 1.3f) }

    @Test
    fun failed() {
        gallery.broken = true
        shot("photos_failed", before = { waitForText("Your photos didn't load") }) { Tab() }
    }

    /** As on a phone with [version] of Android, where seeing every photo takes a permission. */
    private fun onAndroid(version: Int, block: () -> Unit) {
        val real = Build.VERSION.SDK_INT
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", version)
        try {
            block()
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", real)
        }
    }

    @Test
    fun someHidden() = onAndroid(31) {
        photos(0 to listOf("stand_hand_on_hip", "stand_hand_in_hair"))
        shot("photos_some_hidden", before = ::waitForPhotos) { Tab() }
    }

    @Test fun emptyWithSomeHidden() = onAndroid(31) { shot("photos_empty_some_hidden", before = { waitForText("No photos yet") }) { Tab() } }

    @Test fun notAllowed() = onAndroid(28) { shot("photos_not_allowed", before = { waitForText("Let Poseit see your photos") }) { Tab() } }

    private fun openSecond() {
        waitForPhotos()
        compose.onAllNodesWithContentDescription("Photo,", substring = true)[1].performClick()
    }

    @Test
    fun viewer() {
        aWeek()
        shot("photos_viewer", before = {
            waitForPhotos()
            // On its way out of the grid.
            compose.mainClock.autoAdvance = false
            compose.onAllNodesWithContentDescription("Photo,", substring = true)[1].performTouchInput { click() }
            compose.mainClock.advanceTimeBy(48)
            capture("photos_viewer_opening_1")
            compose.mainClock.advanceTimeBy(80)
            capture("photos_viewer_opening_2")
            compose.mainClock.autoAdvance = true
        }) { Tab() }
        compose.onNodeWithContentDescription("More").performClick()
        waitForText("Open in gallery app")
        captureScreenRoboImage("build/screenshots/photos_viewer_menu.png")
        compose.onNodeWithText("Open in gallery app").performClick()
        compose.waitForIdle()
        // And on its way back in.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Back").performClick()
        compose.mainClock.advanceTimeBy(112)
        capture("photos_viewer_closing")
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun deletingInTheViewerGoesOnToTheNextPhoto() {
        aWeek()
        val count = gallery.rows.size
        fun showing(position: String) = compose.waitUntil(5_000) {
            compose.onAllNodesWithContentDescription(position, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        shot("photos_viewer_undo", before = {
            openSecond()
            showing("2 of $count")
            compose.onNodeWithContentDescription("Delete").performClick()
            waitForText("Delete this photo?")
            captureScreenRoboImage("build/screenshots/photos_viewer_delete_dialog.png")
            compose.onNodeWithText("Delete").performClick()
            waitForText("Undo")
            showing("2 of ${count - 1}")
            compose.mainClock.advanceTimeBy(500)
        }) { Tab() }
        compose.onNodeWithText("Undo").performClick()
        showing("2 of $count")
    }

    @Test
    @Config(qualifiers = SMALL)
    fun viewerSmall() { aWeek(); shot("photos_viewer_small", before = ::openSecond) { Tab(fontScale = 1.3f) } }

    @Test
    fun viewerZoomed() {
        aWeek()
        shot("photos_viewer_zoomed", before = {
            openSecond()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("2 of", substring = true).performTouchInput { doubleClick(percentOffset(0.5f, 0.35f)) }
            compose.mainClock.advanceTimeBy(600)
        }) { Tab() }
    }
}
