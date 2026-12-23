package com.poseit.app.ui.components

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

/** Opens the camera. Shrinks to its icon while [grid] scrolls down, out of the way of the pictures. */
@Composable
fun CameraButton(grid: LazyGridState, onClick: () -> Unit) {
    val expanded by remember(grid) { derivedStateOf { !grid.lastScrolledForward || !grid.canScrollBackward } }
    ExtendedFloatingActionButton(
        // Material hides this text from screen readers, whether it shows or not; they read the icon's label.
        text = { Text("Camera") },
        icon = { Sym(PoseitIcons.PhotoCameraFill, "Camera") },
        onClick = onClick,
        expanded = expanded,
    )
}
