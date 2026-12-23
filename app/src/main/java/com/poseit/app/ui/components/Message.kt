package com.poseit.app.ui.components

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

/** Shows [message], a confirmation handed over by the screen that just closed ("Pose deleted"), once in [snackbar]. */
@Composable
fun ShowMessage(message: String?, snackbar: SnackbarHostState, onShown: () -> Unit) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(message) {
        if (message != null) {
            // Shown in its own scope: clearing the message restarts this effect, which must not cut the snackbar off.
            onShown()
            scope.launch { snackbar.showSnackbar(message) }
        }
    }
}
