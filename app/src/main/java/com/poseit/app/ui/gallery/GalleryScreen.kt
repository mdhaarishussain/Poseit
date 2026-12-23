package com.poseit.app.ui.gallery

import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable

/** @param onBack shows a back arrow (opened from the camera); null for the Photos tab, which has [bottomBar] instead */
@Composable
fun GalleryScreen(onOpenCamera: () -> Unit, onBack: (() -> Unit)? = null, bottomBar: @Composable () -> Unit = {}) {
    Scaffold(bottomBar = bottomBar) { it }
}
