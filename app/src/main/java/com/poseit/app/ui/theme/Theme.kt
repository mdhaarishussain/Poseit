package com.poseit.app.ui.theme

import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.poseit.app.ui.findActivity

private val LocalExtraColors = staticCompositionLocalOf { LightExtras }

object PoseitTheme {
    val extra: PoseitExtraColors
        @Composable @ReadOnlyComposable get() = LocalExtraColors.current
}

/** The few layout numbers screens share. Everything else uses multiples of 4dp. */
object Dimens {
    /** Left and right edge of every screen. */
    val screen = 16.dp

    /** Between the cards of a grid or carousel. */
    val gutter = 12.dp

    /** Between the sections of a screen. */
    val section = 32.dp
}

/**
 * Material 3 Expressive with Poseit's colours and type. Follows the phone's light or dark setting; the camera and the
 * photo viewer wrap themselves in [PoseitDarkTheme].
 */
@Composable
fun PoseitTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val outer = LocalDarkScreens.current
    val darkScreens = outer ?: remember { DarkScreenCounter() }
    if (outer == null) SystemBars(darkScreens, dark)
    val colors = if (dark) PoseitDarkColors else PoseitLightColors
    MaterialExpressiveTheme(colorScheme = colors, motionScheme = MotionScheme.expressive(), typography = PoseitTypography) {
        CompositionLocalProvider(
            LocalDarkScreens provides darkScreens,
            LocalExtraColors provides if (dark) DarkExtras else LightExtras,
            LocalContentColor provides colors.onSurface,
            content = content,
        )
    }
}

/**
 * A screen that is dark whatever the phone's setting (camera, photo viewer): dark colours, dark system bars, and night
 * mode reported to the bottom sheets and dialogs it opens.
 */
@Composable
fun PoseitDarkTheme(content: @Composable () -> Unit) {
    val counter = LocalDarkScreens.current
    DisposableEffect(counter) {
        counter?.let { it.count++ }
        onDispose { counter?.let { it.count-- } }
    }
    val config = LocalConfiguration.current
    val night = remember(config) {
        Configuration(config).apply { uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES }
    }
    CompositionLocalProvider(LocalConfiguration provides night) { PoseitTheme(dark = true, content = content) }
}

/**
 * How many always-dark screens are composed. During a screen change two screens are composed at once, so they don't set
 * and restore the window's bars themselves: they count in and out, and the outermost theme is the single owner.
 */
@Stable
internal class DarkScreenCounter {
    var count by mutableIntStateOf(0)
}

private val LocalDarkScreens = staticCompositionLocalOf<DarkScreenCounter?> { null }

/** Light or dark system bars: their icons and, where Android draws a scrim of its own behind the buttons, that too. */
@Composable
private fun SystemBars(counter: DarkScreenCounter, darkTheme: Boolean) {
    val view = LocalView.current
    val activity = remember(view) { view.context.findActivity() as? ComponentActivity }
    val dark = darkTheme || counter.count > 0
    DisposableEffect(activity, dark) {
        activity?.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { dark },
            navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { dark },
        )
        onDispose {}
    }
}

/** Behind the navigation buttons on Android 8 and 9, where the bar can't be see-through and stay readable. */
private val LightScrim = AndroidColor.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = AndroidColor.argb(0x80, 0x1B, 0x1B, 0x1B)
