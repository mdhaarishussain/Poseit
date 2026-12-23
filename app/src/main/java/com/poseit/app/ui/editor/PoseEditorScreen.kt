package com.poseit.app.ui.editor

import androidx.compose.runtime.Composable

/** @param onSaved the saved pose's id and what to tell the user ("Pose saved") */
@Composable
fun PoseEditorScreen(basePoseId: String?, onBack: () -> Unit, onSaved: (id: String, message: String) -> Unit) {
}
