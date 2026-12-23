package com.poseit.app.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/**
 * The menu of a button: rounded, and a little away from the bar the button is in.
 *
 * @param gap how far below the button it opens; negative for a button at the bottom of the screen, whose menu opens above
 */
@Composable
fun PopupMenu(expanded: Boolean, onDismiss: () -> Unit, gap: Dp = 8.dp, content: @Composable ColumnScope.() -> Unit) =
    DropdownMenu(expanded, onDismiss, offset = DpOffset(0.dp, gap), shape = MaterialTheme.shapes.large, content = content)
