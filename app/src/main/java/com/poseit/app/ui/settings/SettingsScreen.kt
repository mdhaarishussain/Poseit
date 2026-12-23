package com.poseit.app.ui.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poseit.app.BuildConfig
import com.poseit.app.appContainer
import com.poseit.app.data.AppSettings
import com.poseit.app.data.COUNTDOWN_CHOICES
import com.poseit.app.data.GridType
import com.poseit.app.data.GuideStyle
import com.poseit.app.data.Strictness
import com.poseit.app.data.countdownChoiceFor
import com.poseit.app.ui.components.BackButton
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens

/** One list; a change is saved the moment it is made. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onShowIntro: () -> Unit, onOpenCredits: () -> Unit) {
    val appContext = LocalContext.current.applicationContext
    val viewModel: SettingsViewModel = viewModel {
        val container = appContext.appContainer
        SettingsViewModel(container.settingsRepository, container.poseRepository, appContext.contentResolver)
    }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val poseCount by viewModel.customPoseCount.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    val backUp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PoseBackup.MIME_TYPE)) { uri ->
        if (uri != null) viewModel.exportTo(uri)
    }
    val bringBack = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importFrom(uri)
    }
    fun pickFile(launch: () -> Unit) = try {
        launch()
    } catch (_: ActivityNotFoundException) {
        viewModel.showMessage("This phone has no app for choosing files")
    }

    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { LargeFlexibleTopAppBar(title = { Text("Settings") }, navigationIcon = { BackButton(onBack) }, scrollBehavior = scroll) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        // Null for the moment it takes to read them, so no switch jumps from its default to the real value.
        val current = settings ?: return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + Dimens.section),
            verticalArrangement = Arrangement.spacedBy(Dimens.section),
        ) {
            item(key = "taking") { TakingPhotos(current, viewModel::update) }
            item(key = "help") { HelpWhilePosing(current, viewModel::update) }
            item(key = "photos") { Photos(current, viewModel::update) }
            item(key = "app") {
                PosesAndApp(
                    poseCount = poseCount,
                    busy = busy,
                    onBackUp = { pickFile { backUp.launch(PoseBackup.FILE_NAME) } },
                    onBringBack = { pickFile { bringBack.launch(PoseBackup.IMPORT_MIME_TYPES) } },
                    onShowIntro = onShowIntro,
                    onOpenCredits = onOpenCredits,
                )
            }
        }
    }
}

private typealias Update = ((AppSettings) -> AppSettings) -> Unit

@Composable
private fun TakingPhotos(s: AppSettings, update: Update) = RowGroup(
    "Taking photos",
    listOf(
        { shapes ->
            SwitchRow("Take the photo for me", shapes, s.autoCapture, { on -> update { it.copy(autoCapture = on) } }, "As soon as you match the pose")
        },
        { shapes ->
            ChoiceRow(
                title = "How closely to match",
                shapes = shapes,
                options = Strictness.entries,
                selected = s.strictness,
                onSelect = { choice -> update { it.copy(strictness = choice) } },
                label = Strictness::label,
                text = when (s.strictness) {
                    Strictness.EASY -> "Roughly the same pose. Good for groups and children."
                    Strictness.NORMAL -> "Close to the picture"
                    Strictness.STRICT -> "Almost exactly like the picture"
                },
            )
        },
        { shapes ->
            ChoiceRow(
                title = "Countdown before the photo",
                shapes = shapes,
                options = COUNTDOWN_CHOICES,
                selected = countdownChoiceFor(s.countdownSeconds),
                onSelect = { seconds -> update { it.copy(countdownSeconds = seconds) } },
                label = { if (it == 0) "None" else "$it s" },
                spoken = { if (it == 0) "No countdown" else "$it seconds" },
            )
        },
        { shapes ->
            SwitchRow("Raise a hand to start", shapes, s.handRaise, { on -> update { it.copy(handRaise = on) } }, "Starts the countdown from afar")
        },
    ),
)

@Composable
private fun HelpWhilePosing(s: AppSettings, update: Update) = RowGroup(
    "Help while posing",
    listOf(
        { shapes ->
            SwitchRow("Spoken help", shapes, s.voiceGuidance, { on -> update { it.copy(voiceGuidance = on) } }, "Hints and countdown, out loud")
        },
        { shapes ->
            ChoiceRow(
                title = "Guide",
                shapes = shapes,
                options = GuideStyle.entries,
                selected = s.guide,
                onSelect = { choice -> update { it.copy(guide = choice) } },
                label = { if (it == GuideStyle.PICTURE) "Picture" else it.label },
                text = when (s.guide) {
                    GuideStyle.OUTLINE -> "An outline to step into"
                    GuideStyle.PICTURE -> "A see-through picture over you"
                    GuideStyle.OFF -> "Only the small picture in the corner"
                },
                spoken = GuideStyle::label,
                trailing = { GuidePreview(s.guide) },
            )
        },
        { shapes -> SwitchRow("Vibrate", shapes, s.haptics, { on -> update { it.copy(haptics = on) } }) },
        { shapes -> SwitchRow("Shutter sound", shapes, s.shutterSound, { on -> update { it.copy(shutterSound = on) } }) },
    ),
)

@Composable
private fun Photos(s: AppSettings, update: Update) = RowGroup(
    "Photos",
    listOf(
        { shapes ->
            SwitchRow("Save selfies as in the mirror", shapes, s.mirrorFrontPhotos, { on -> update { it.copy(mirrorFrontPhotos = on) } }, "As you see yourself on screen")
        },
        { shapes ->
            ChoiceRow(
                title = "Grid lines",
                shapes = shapes,
                options = GridType.entries,
                selected = s.grid,
                onSelect = { choice -> update { it.copy(grid = choice) } },
                label = {
                    when (it) {
                        GridType.NONE -> "Off"
                        GridType.THIRDS -> "Thirds"
                        GridType.GOLDEN -> "Golden"
                        GridType.CENTER -> "Centre"
                    }
                },
                spoken = GridType::label,
            )
        },
        { shapes -> SwitchRow("Level", shapes, s.showLevel, { on -> update { it.copy(showLevel = on) } }, "Shows when the phone is tilted") },
        { shapes ->
            SwitchRow("Better body tracking", shapes, s.accurateModel, { on -> update { it.copy(accurateModel = on) } }, "More exact, but slower")
        },
    ),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PosesAndApp(
    poseCount: Int,
    busy: Boolean,
    onBackUp: () -> Unit,
    onBringBack: () -> Unit,
    onShowIntro: () -> Unit,
    onOpenCredits: () -> Unit,
) = RowGroup(
    "Your poses and the app",
    listOf(
        { shapes ->
            ActionRow(
                "Back up my poses",
                shapes,
                onBackUp,
                text = if (poseCount == 0) "You haven't made any poses yet" else "Saves ${PoseBackup.poses(poseCount)} to a file, without their photos",
                enabled = poseCount > 0 && !busy,
                trailing = if (busy) ({ CircularProgressIndicator(Modifier.size(24.dp)) }) else null,
            )
        },
        { shapes -> ActionRow("Bring back a backup", shapes, onBringBack, text = "Adds the poses from a backup file", enabled = !busy) },
        { shapes -> ActionRow("Show the intro again", shapes, onShowIntro) },
        { shapes -> ActionRow("Credits and licences", shapes, onOpenCredits, trailing = { Sym(PoseitIcons.ChevronRight, null) }) },
        { shapes ->
            InfoRow("Version ${BuildConfig.VERSION_NAME}", shapes, text = "Works offline. What the camera sees and your photos stay on this phone.")
        },
    ),
)
