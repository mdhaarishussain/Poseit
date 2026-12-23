package com.poseit.app.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.rememberAsyncImagePainter
import com.poseit.app.appContainer
import com.poseit.app.data.PoseSamples
import com.poseit.app.ui.components.BackButton
import com.poseit.app.ui.components.Loading
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.create.LeaveDialog
import com.poseit.app.ui.theme.Dimens
import kotlinx.coroutines.launch

/**
 * Draw a pose by dragging someone's arms and legs, or change one: [basePoseId] is the pose to start from, null for
 * someone just standing there.
 *
 * @param onSaved the saved pose's id and what to tell the user ("Pose saved")
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PoseEditorScreen(basePoseId: String?, onBack: () -> Unit, onSaved: (id: String, message: String) -> Unit) {
    val context = LocalContext.current
    val viewModel: PoseEditorViewModel = viewModel(key = "editor:${basePoseId.orEmpty()}") {
        PoseEditorViewModel(context.appContainer.poseRepository, basePoseId, createSavedStateHandle())
    }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val saved by rememberUpdatedState(onSaved)
    var naming by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var showPicture by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is EditorEvent.Saved -> {
                    naming = false
                    saved(event.id, event.message)
                }
                is EditorEvent.Message -> scope.launch { snackbar.showSnackbar(event.text) }
            }
        }
    }

    // Derived, so that a drag, which changes the figures all the time, doesn't recompose the screen.
    val changed by remember(viewModel) { derivedStateOf { viewModel.isDirty } }
    BackHandler(enabled = changed && !naming) { leaving = true }

    val pictureSource = remember(viewModel.base) { viewModel.base?.let(PoseSamples::picture) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(viewModel.base?.name ?: "Draw a pose", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton({ if (changed) leaving = true else onBack() }) },
                actions = {
                    Button(
                        { naming = true },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.padding(end = 12.dp),
                        enabled = !viewModel.loading,
                    ) { Text("Save") }
                },
            )
        },
        bottomBar = {
            Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(Dimens.screen), contentAlignment = Alignment.Center) {
                Tools(viewModel, showPicture.takeIf { pictureSource != null }, { showPicture = it })
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        if (viewModel.loading) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) { Loading() }
        } else {
            Column(Modifier.fillMaxSize().padding(pad)) {
                Hint(viewModel)
                val picture = if (pictureSource != null && showPicture) rememberAsyncImagePainter(pictureSource) else null
                EditorCanvas(viewModel, picture, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }

    if (naming) SaveSheet(viewModel, onDismiss = { naming = false })
    if (leaving) {
        LeaveDialog("Your changes to this pose aren't saved yet.", onLeave = { leaving = false; onBack() }, onStay = { leaving = false })
    }
}

/** One line on how it works, gone after the first change; with several people, how to switch between them. */
@Composable
private fun Hint(viewModel: PoseEditorViewModel) {
    var touched by rememberSaveable { mutableStateOf(false) }
    if (viewModel.canUndo) LaunchedEffect(Unit) { touched = true }
    val several by remember(viewModel) { derivedStateOf { viewModel.figures.size > 1 } }
    val text = when {
        several -> "Tap a person to change them"
        touched -> ""
        else -> "Drag the dots to change the pose"
    }
    // Keeps its height when empty: the picture below mustn't jump.
    Crossfade(text, Modifier.fillMaxWidth().heightIn(min = 40.dp)) {
        Text(
            it,
            Modifier.fillMaxWidth().padding(horizontal = Dimens.screen, vertical = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The tools under the picture.
 * @param showPicture whether the pose's picture shows behind the figure; null when it has none
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Tools(viewModel: PoseEditorViewModel, showPicture: Boolean?, onShowPicture: (Boolean) -> Unit) {
    HorizontalFloatingToolbar(expanded = true) {
        Tool(PoseitIcons.Undo, "Undo", viewModel::undo, viewModel.canUndo)
        Tool(PoseitIcons.Redo, "Redo", viewModel::redo, viewModel.canRedo)
        Tool(PoseitIcons.Flip, "Flip left and right", viewModel::mirrorSelected, !viewModel.loading)
        ToolMenu(PoseitIcons.Group, "People") { close ->
            MenuItem("Add a person", PoseitIcons.PersonAdd, viewModel.canAddPerson) { close(); viewModel.addPerson() }
            MenuItem("Remove this person", PoseitIcons.PersonRemove, viewModel.canRemovePerson) { close(); viewModel.removeSelected() }
        }
        ToolMenu(PoseitIcons.MoreVert, "More") { close ->
            MenuItem("Start again", PoseitIcons.RestartAlt, viewModel.canReset) { close(); viewModel.reset() }
            if (showPicture != null) {
                MenuItem(
                    if (showPicture) "Hide the picture" else "Show the picture",
                    if (showPicture) PoseitIcons.VisibilityOff else PoseitIcons.Visibility,
                ) { close(); onShowPicture(!showPicture) }
            }
        }
    }
}

/** An icon that says its name when held. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Tool(icon: Int, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick, shapes = IconButtonDefaults.shapes(), enabled = enabled) { Sym(icon, label) }
    }
}

@Composable
private fun ToolMenu(icon: Int, label: String, items: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Tool(icon, label, { open = true })
        DropdownMenu(open, { open = false }) { items { open = false } }
    }
}

@Composable
private fun MenuItem(text: String, icon: Int, enabled: Boolean = true, onClick: () -> Unit) =
    DropdownMenuItem(text = { Text(text) }, onClick = onClick, leadingIcon = { Sym(icon, null) }, enabled = enabled)
