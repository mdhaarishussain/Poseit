package com.poseit.app.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Below this [windowHeight] a phone counts as short, like the 640dp of a small old one. */
val SHORT_WINDOW = 700.dp

/** The height of the whole window. The configuration's leaves out the system bars on some Android versions only. */
@Composable
fun windowHeight(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }

/** The height of the window between the status bar and the navigation bar. */
@Composable
fun usableHeight(): Dp {
    val bars = WindowInsets.systemBars.asPaddingValues()
    return windowHeight() - bars.calculateTopPadding() - bars.calculateBottomPadding()
}
