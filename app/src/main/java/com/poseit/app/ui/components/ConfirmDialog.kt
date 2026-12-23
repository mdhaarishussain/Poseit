package com.poseit.app.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/**
 * Asks before something is gone: deleted, or left without saving.
 *
 * @param confirm the button that goes ahead, in red when [forGood]; [dismiss] is the one that changes nothing
 */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismiss: String = "Cancel",
    forGood: Boolean = false,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = {
        val color = if (forGood) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        TextButton(onConfirm, shapes = ButtonDefaults.shapes(), colors = ButtonDefaults.textButtonColors(contentColor = color)) { Text(confirm) }
    },
    dismissButton = { TextButton(onDismiss, shapes = ButtonDefaults.shapes()) { Text(dismiss) } },
)
