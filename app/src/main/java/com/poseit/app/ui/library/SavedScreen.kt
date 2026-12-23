package com.poseit.app.ui.library

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.poseit.app.appContainer
import com.poseit.app.ui.components.EmptyState
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens
import kotlinx.coroutines.launch

/** The two halves of the Saved tab. */
internal enum class SavedPart(val label: String) { FAVORITES("Favourites"), MINE("My poses") }

/**
 * The poses the user keeps: favourites and their own.
 *
 * @param onBrowse goes to the Poses tab
 * @param message a one-off confirmation from the screen that just closed ("Pose deleted"); call [onMessageShown] once shown
 */
@Composable
fun SavedScreen(
    onOpenPose: (String) -> Unit,
    onOpenCamera: (String?) -> Unit,
    onCreateFromPhoto: () -> Unit,
    onOpenEditor: () -> Unit,
    onBrowse: () -> Unit,
    message: String? = null,
    onMessageShown: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    val context = LocalContext.current.applicationContext
    val vm: SavedViewModel = viewModel(factory = viewModelFactory { initializer { SavedViewModel(context.appContainer.poseRepository) } })
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(message) {
        if (message != null) {
            // Shown in its own scope: clearing the message restarts this effect, which must not cut the snackbar off.
            onMessageShown()
            scope.launch { snackbar.showSnackbar(message) }
        }
    }
    SavedContent(
        state = state,
        onOpenPose = onOpenPose,
        onOpenCamera = { onOpenCamera(null) },
        onCreateFromPhoto = onCreateFromPhoto,
        onDraw = onOpenEditor,
        onBrowse = onBrowse,
        onRemoveFavorite = { id ->
            vm.toggleFavorite(id)
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                if (snackbar.showSnackbar("Removed from favourites", "Undo") == SnackbarResult.ActionPerformed) vm.toggleFavorite(id)
            }
        },
        snackbar = snackbar,
        bottomBar = bottomBar,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SavedContent(
    state: SavedUiState,
    onOpenPose: (String) -> Unit,
    onOpenCamera: () -> Unit,
    onCreateFromPhoto: () -> Unit,
    onDraw: () -> Unit,
    onBrowse: () -> Unit,
    onRemoveFavorite: (String) -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    startWith: SavedPart = SavedPart.FAVORITES,
    bottomBar: @Composable () -> Unit = {},
) {
    var part by rememberSaveable { mutableStateOf(startWith) }
    val grids = SavedPart.entries.associateWith { rememberLazyGridState() }
    val grid = grids.getValue(part)
    val columns = poseColumns()
    val poses = remember(state, part, columns) {
        LibraryFiltering.inRows(if (part == SavedPart.FAVORITES) state.favorites else state.mine, columns)
    }
    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text("Saved", style = MaterialTheme.typography.headlineMedium) })
                PartSwitch(part, onSelect = { part = it })
            }
        },
        bottomBar = bottomBar,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = { if (poses.isNotEmpty()) CameraButton(grid, onOpenCamera) },
    ) { pad ->
        when {
            state.loading -> {}

            poses.isEmpty() -> Box(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())) {
                if (part == SavedPart.FAVORITES) NoFavorites(onBrowse) else NoOwnPoses(onCreateFromPhoto, onDraw)
            }

            else -> PoseGrid(grid, columns, pad) {
                if (part == SavedPart.MINE) {
                    fullWidth("add") { AddPose(onCreateFromPhoto, onDraw, Modifier.padding(bottom = 8.dp)) }
                }
                poseItems(
                    poses = poses,
                    favorites = if (part == SavedPart.FAVORITES) poses.mapTo(HashSet()) { it.id } else emptySet(),
                    onOpenPose = onOpenPose,
                    onToggleFavorite = if (part == SavedPart.FAVORITES) onRemoveFavorite else null,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PartSwitch(selected: SavedPart, onSelect: (SavedPart) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = Dimens.screen, end = Dimens.screen, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        for (part in SavedPart.entries) {
            ToggleButton(
                checked = part == selected,
                onCheckedChange = { onSelect(part) },
                shapes = if (part == SavedPart.entries.first()) {
                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { role = Role.RadioButton },
            ) { Text(part.label) }
        }
    }
}

@Composable
private fun NoFavorites(onBrowse: () -> Unit) = EmptyState(
    icon = PoseitIcons.Favorite,
    title = "No favourites yet",
    body = "Tap the heart on a pose you like and it waits for you here.",
    action = { Button(onBrowse, shapes = ButtonDefaults.shapes()) { Text("Look at poses") } },
)

@Composable
private fun NoOwnPoses(onCreateFromPhoto: () -> Unit, onDraw: () -> Unit) = EmptyState(
    icon = PoseitIcons.PersonAdd,
    title = "Add your own pose",
    body = "Seen a photo you’d love to copy? Pick it, and Poseit turns it into a pose. Or draw one yourself.",
    action = {
        Column(Modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onCreateFromPhoto, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                ButtonLabel(PoseitIcons.AddPhotoAlternate, "From a photo")
            }
            FilledTonalButton(onDraw, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                ButtonLabel(PoseitIcons.Draw, "Draw one")
            }
        }
    },
)

/** The two ways to a pose of your own, side by side. */
@Composable
private fun AddPose(onCreateFromPhoto: () -> Unit, onDraw: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(onCreateFromPhoto, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            ButtonLabel(PoseitIcons.AddPhotoAlternate, "From a photo")
        }
        FilledTonalButton(onDraw, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            ButtonLabel(PoseitIcons.Draw, "Draw one")
        }
    }
}

@Composable
private fun ButtonLabel(@DrawableRes icon: Int, text: String) {
    Sym(icon, null, Modifier.size(ButtonDefaults.IconSize))
    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
    Text(text, maxLines = 1)
}
