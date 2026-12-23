package com.poseit.app.ui.library

import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable

/**
 * @param onOpenPose opens a pose's page
 * @param onOpenCamera opens the camera with a pose, or with none
 */
@Composable
fun LibraryScreen(
    onOpenPose: (String) -> Unit,
    onOpenCamera: (String?) -> Unit,
    onOpenSettings: () -> Unit,
    bottomBar: @Composable () -> Unit = {},
) {
    Scaffold(bottomBar = bottomBar) { it }
}
