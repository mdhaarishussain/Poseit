package com.poseit.app.ui.components

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

/**
 * Opens the camera. It says so in words only while [grid] is at its very top and there is [room] for them; from then on,
 * and always on a short phone, it is its icon, out of the way of the pictures.
 */
@Composable
fun CameraButton(grid: LazyGridState, onClick: () -> Unit, room: Boolean = windowHeight() >= SHORT_WINDOW) {
    val atTop by remember(grid) { derivedStateOf { !grid.canScrollBackward } }
    ExtendedFloatingActionButton(
        // Material hides this text from screen readers, whether it shows or not; they read the icon's label.
        text = { Text("Camera") },
        icon = { Sym(PoseitIcons.PhotoCameraFill, "Camera") },
        onClick = onClick,
        expanded = room && atTop,
    )
}
