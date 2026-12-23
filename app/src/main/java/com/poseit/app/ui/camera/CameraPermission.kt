package com.poseit.app.ui.camera

import android.Manifest
import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.poseit.app.ui.components.MainButton
import com.poseit.app.ui.components.PoseImage
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.findActivity
import com.poseit.app.ui.openAppSettings
import com.poseit.app.ui.theme.Dimens

private const val PREFS = "poseit_camera_permissions"

/**
 * One runtime permission. It remembers a refusal, because Android answers "never asked", "allowed only that time" and
 * "denied for good" the same way.
 */
@Stable
internal class PermissionState(private val context: Context, val permission: String) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var granted by mutableStateOf(context.hasPermission(permission))
        private set
    var deniedForGood by mutableStateOf(false)
        private set

    /** Not the name it had until 1.2.0, which was also set for a yes. */
    private val key = "$permission refused"

    /** The user was asked and said no; forgotten with their next yes. */
    val askedBefore: Boolean get() = prefs.getBoolean(key, false)

    /** The question was closed without an answer, or never shown. */
    private var unanswered = false

    fun refresh() = update(context.hasPermission(permission))

    fun onResult(isGranted: Boolean) {
        // After a first no Android lets an app ask once more. If it doesn't, there was no answer; twice in a row means that
        // the question can't be asked at all.
        if (!isGranted) {
            if (canAskAgain() || unanswered) prefs.edit { putBoolean(key, true) }
            unanswered = true
        }
        update(isGranted)
    }

    private fun update(isGranted: Boolean) {
        granted = isGranted
        if (isGranted && askedBefore) prefs.edit { remove(key) }
        deniedForGood = !isGranted && askedBefore && !canAskAgain()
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
        MainButton(
            if (deniedForGood) "Open settings" else "Allow camera",
            if (deniedForGood) onOpenSettings else onAllow,
            Modifier.padding(Dimens.screen),
        )
    }
}
