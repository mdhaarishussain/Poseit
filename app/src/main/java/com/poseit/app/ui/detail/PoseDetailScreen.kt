package com.poseit.app.ui.detail

import androidx.compose.runtime.Composable

/**
 * @param onTryPose opens the camera with the pose, mirrored or not
 * @param onOpenPose opens another pose's page (similar poses)
 * @param message a one-off confirmation ("Pose saved"); call [onMessageShown] once shown
 */
@Composable
fun PoseDetailScreen(
    poseId: String,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onTryPose: (id: String, mirrored: Boolean) -> Unit,
    onEdit: (String) -> Unit,
    onOpenPose: (String) -> Unit,
    message: String? = null,
    onMessageShown: () -> Unit = {},
) {
}
