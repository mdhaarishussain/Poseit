package com.poseit.app.ui.library

import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable

/**
 * @param onBrowse goes to the Poses tab
 * @param message a one-off confirmation from the screen that just closed ("Pose deleted"); call [onMessageShown] once shown
 */
@Composable
fun SavedScreen(
    onOpenPose: (String) -> Unit,
    onOpenCamera: (String?) -> Unit,
    onCreateFromPhoto: () -> Unit,
    onOpenEditor: () -> Unit,
    onBrowse: () -> Unit,
    message: String? = null,
    onMessageShown: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    Scaffold(bottomBar = bottomBar) { it }
}
