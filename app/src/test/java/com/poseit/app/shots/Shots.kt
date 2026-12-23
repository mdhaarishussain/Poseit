package com.poseit.app.shots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.poseit.app.PoseitApp
import com.poseit.app.data.PosePhotos
import com.poseit.app.ui.theme.PoseitTheme
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The phone the app is tuned for, a Samsung Galaxy M32 5G: 720 x 1600 at 320 dpi. */
const val M32 = "w360dp-h800dp-xhdpi"

/** A small old phone: 720 x 1280 at 320 dpi. */
const val SMALL = "w360dp-h640dp-xhdpi"

/**
 * Pictures of screens, drawn on the JVM into app/build/screenshots/. Extend it, one test per picture:
 *
 *     class LibraryShots : Shots() {
 *         @Test fun library() = shot("library") { LibraryScreen({}, {}, {}) }
 *         @Test fun libraryDark() = shot("library", dark = true) { LibraryScreen({}, {}, {}) }
 *     }
 *
 * Run: ./gradlew :app:testDebugUnitTest --tests 'com.poseit.app.shots.*'
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = M32)
abstract class Shots {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    val app: PoseitApp get() = ApplicationProvider.getApplicationContext()

    // Pictures decode inside the frame that asks for them, so a capture never shows a placeholder.
    @OptIn(DelicateCoilApi::class)
    @Before
    fun decodeInline() {
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(app).coroutineContext(Dispatchers.Unconfined).build())
        PosePhotos.ioDispatcher = Dispatchers.Unconfined
    }

    @After
    fun restore() {
        PosePhotos.ioDispatcher = Dispatchers.IO
    }

    /** @param before clicks, scrolls or waits to do before the picture is taken */
    protected fun shot(name: String, dark: Boolean = false, before: () -> Unit = {}, content: @Composable () -> Unit) {
        compose.setContent {
            PoseitTheme(dark = dark) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content) }
        }
        compose.waitForIdle()
        before()
        compose.waitForIdle()
        capture(if (dark) "${name}_dark" else name)
    }

    /** Makes room for a status bar and three navigation buttons, as on the phone; without it the screen has neither. */
    protected fun systemBars() {
        val density = app.resources.displayMetrics.density
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (28 * density).toInt(), 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (48 * density).toInt()))
            .build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets) }
        compose.waitForIdle()
    }

    /** [content] with the font size set to 130 %. */
    @Composable
    protected fun LargeText(content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f), content = content)

    /** Another picture of what is on screen now. */
    protected fun capture(name: String) = compose.onRoot().captureRoboImage("build/screenshots/$name.png")
}
