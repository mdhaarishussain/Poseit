package com.poseit.app.ui.camera

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.ui.components.PoseImage
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens

private const val PREFS = "poseit_camera_permissions"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Opens Poseit's page in the system settings, where a permission that was denied for good can be given. */
internal fun Context.openAppSettings() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        safely { startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/**
 * One runtime permission. It remembers whether it was ever asked for, because Android answers "never asked" and "denied
 * for good" the same way.
 */
@Stable
internal class PermissionState(private val context: Context, val permission: String) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var granted by mutableStateOf(context.hasPermission(permission))
        private set
    var deniedForGood by mutableStateOf(false)
        private set

    val askedBefore: Boolean get() = prefs.getBoolean(permission, false)

    fun refresh() {
        granted = context.hasPermission(permission)
        deniedForGood = !granted && askedBefore && !canAskAgain()
    }

    fun onResult(isGranted: Boolean) {
        prefs.edit { putBoolean(permission, true) }
        granted = isGranted
        deniedForGood = !isGranted && !canAskAgain()
    }

    private fun canAskAgain(): Boolean {
        val activity = context.findActivity() ?: return true
        return ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
    }
}

/** A [PermissionState] and the way to ask for it. Looks again whenever the screen resumes, for example from the settings. */
@Composable
internal fun rememberPermission(permission: String, onResult: (Boolean) -> Unit = {}): Pair<PermissionState, () -> Unit> {
    val context = LocalContext.current
    val state = remember(permission) { PermissionState(context, permission) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        state.onResult(granted)
        onResult(granted)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state.refresh() }
    val request: () -> Unit = remember(launcher) {
        {
            try {
                launcher.launch(permission)
            } catch (e: RuntimeException) {
                // No permission dialog on this device, or the launcher isn't registered yet.
                Log.w(CAMERA_TAG, "Permission request failed", e)
                state.refresh()
            }
        }
    }
    return state to request
}

/** [content] once the camera may be used. The system asks by itself the first time; after that a button does. */
@Composable
internal fun CameraPermissionGate(pose: PoseTemplate, onBack: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val (camera, ask) = rememberPermission(Manifest.permission.CAMERA)
    LaunchedEffect(Unit) { if (!camera.granted && !camera.askedBefore) ask() }
    if (camera.granted) {
        content()
    } else {
        CameraPermissionScreen(pose, camera.deniedForGood, onAllow = ask, onOpenSettings = context::openAppSettings, onBack = onBack)
    }
}

/** Why Poseit needs the camera, shown with what it will do: the pose, and the word you are waiting for. */
@Composable
internal fun CameraPermissionScreen(
    pose: PoseTemplate,
    deniedForGood: Boolean,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim).safeDrawingPadding()) {
        IconButton(onBack, shapes = IconButtonDefaults.shapes(), modifier = Modifier.padding(horizontal = 4.dp)) { Sym(PoseitIcons.Close, "Close camera") }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val pictureHeight = (maxHeight - 220.dp).coerceIn(180.dp, 420.dp)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(contentAlignment = Alignment.BottomCenter) {
                    // The pill hangs over the picture's edge, clear of the legs; a small picture has no room for it.
                    val withCue = pictureHeight >= 280.dp
                    PoseImage(
                        pose,
                        Modifier.padding(bottom = if (withCue) 28.dp else 0.dp).height(pictureHeight - if (withCue) 28.dp else 0.dp).aspectRatio(3f / 4f),
                        shape = MaterialTheme.shapes.extraLarge,
                    )
                    if (withCue) CuePill(Cue("Hold still", CueTone.MATCHED, PoseitIcons.Check), {}, Modifier.widthIn(max = 260.dp))
                }
                Text(
                    "Let Poseit see you",
                    Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    if (deniedForGood) {
                        "The camera is switched off for Poseit. Allow it in the settings, under Permissions."
                    } else {
                        "The camera compares you with the picture and tells you what to change. Nothing leaves your phone."
                    },
                    Modifier.widthIn(max = 420.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Button(
            if (deniedForGood) onOpenSettings else onAllow,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().padding(Dimens.screen).heightIn(min = 56.dp),
        ) { Text(if (deniedForGood) "Open settings" else "Allow camera", style = MaterialTheme.typography.titleMedium) }
    }
}
