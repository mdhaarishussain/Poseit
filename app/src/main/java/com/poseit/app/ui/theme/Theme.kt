package com.poseit.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.view.Window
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
import androidx.core.view.WindowCompat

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
    if (outer == null) SystemBarIconsOwner(darkScreens, dark)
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
 * A screen that is dark whatever the phone's setting (camera, photo viewer): dark colours, white system-bar icons, and
 * night mode reported to the bottom sheets and dialogs it opens.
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
 * and restore the window's icons themselves: they count in and out, and the outermost theme is the single owner.
 */
@Stable
internal class DarkScreenCounter {
    var count by mutableIntStateOf(0)
}

private val LocalDarkScreens = staticCompositionLocalOf<DarkScreenCounter?> { null }

@Composable
private fun SystemBarIconsOwner(counter: DarkScreenCounter, darkTheme: Boolean) {
    val view = LocalView.current
    val window = remember(view) { view.context.findActivityWindow() }
    val whiteIcons = darkTheme || counter.count > 0
    DisposableEffect(window, whiteIcons) {
        window?.let { WindowCompat.getInsetsController(it, view) }?.run {
            isAppearanceLightStatusBars = !whiteIcons
            isAppearanceLightNavigationBars = !whiteIcons
        }
        onDispose {}
    }
}

private tailrec fun Context.findActivityWindow(): Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findActivityWindow()
    else -> null
}
