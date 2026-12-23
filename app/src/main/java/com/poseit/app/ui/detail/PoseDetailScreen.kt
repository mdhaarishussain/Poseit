package com.poseit.app.ui.detail

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.poseit.app.appContainer
import com.poseit.app.data.PosePhoto
import com.poseit.app.pose.CameraAdvice
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.ShotType
import com.poseit.app.ui.components.BackButton
import com.poseit.app.ui.components.EmptyState
import com.poseit.app.ui.components.FavoriteButton
import com.poseit.app.ui.components.Loading
import com.poseit.app.ui.components.MainButton
import com.poseit.app.ui.components.PoseCard
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.SectionTitle
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.library.isCustom
import com.poseit.app.ui.library.isWide
import com.poseit.app.ui.library.rowAspect
import com.poseit.app.ui.theme.Dimens
import kotlinx.coroutines.launch

/**
 * The page of a pose: its picture, how to do it, where to put the phone, and the way into the camera.
 *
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
    val context = LocalContext.current.applicationContext
    val vm: PoseDetailViewModel = viewModel(
        key = "pose_$poseId",
        factory = viewModelFactory { initializer { PoseDetailViewModel(poseId, context.appContainer.poseRepository) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val deleted by vm.deleted.collectAsStateWithLifecycle()
    LaunchedEffect(deleted) { if (deleted) onDeleted() }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(message) {
        if (message != null) {
            // Shown in its own scope: clearing the message restarts this effect, which must not cut the snackbar off.
            onMessageShown()
            scope.launch { snackbar.showSnackbar(message) }
        }
    }

    when (val s = state) {
        is PoseDetailUiState.Ready -> PosePage(
            state = s,
            photo = remember(s.pose) { context.appContainer.posePhotos.photoFor(s.pose) },
            onBack = onBack,
            onTryPose = { mirrored -> onTryPose(s.pose.id, mirrored) },
            onEdit = { onEdit(s.pose.id) },
            onDelete = vm::delete,
            onToggleFavorite = vm::toggleFavorite,
            onOpenPose = onOpenPose,
            snackbar = snackbar,
        )

        else -> NoPose(loading = s is PoseDetailUiState.Loading, onBack = onBack)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NoPose(loading: Boolean, onBack: () -> Unit) {
    Scaffold(
        topBar = { TopAppBar(title = {}, navigationIcon = { BackButton(onBack) }) },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
            if (loading) {
                Loading()
            } else {
                EmptyState(
                    icon = PoseitIcons.Search,
                    title = "This pose isn’t available any more",
                    body = "It may have been deleted. There are plenty of others to try.",
                    action = { Button(onBack, shapes = ButtonDefaults.shapes()) { Text("Back to poses") } },
                )
            }
        }
    }
}

@Composable
internal fun PosePage(
    state: PoseDetailUiState.Ready,
    photo: PosePhoto?,
    onBack: () -> Unit,
    onTryPose: (mirrored: Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenPose: (String) -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val pose = state.pose
    var mirrored by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    var pictureHeight by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            PoseTopBar(pose, scroll, pictureHeight, onBack) { pictureGone ->
                if (!pictureGone) FlipButton(mirrored, { mirrored = it })
                FavoriteButton(state.isFavorite, onToggleFavorite, Modifier.padding(horizontal = 4.dp))
                PoseMenu(pose, onEdit, onDelete = { confirmDelete = true })
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                MainButton(
                    "Try this pose",
                    onClick = { onTryPose(mirrored) },
                    modifier = Modifier.navigationBarsPadding().padding(horizontal = Dimens.screen, vertical = 12.dp),
                    icon = PoseitIcons.PhotoCameraFill,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
            // The people of a wide picture would be behind the buttons: it starts below them.
            val top = if (pose.isWide) statusBar + TopAppBarDefaults.TopAppBarExpandedHeight else statusBar
            // The picture leaves room for the name and the first line about it.
            val room = maxHeight - top - with(LocalDensity.current) { NAME_ROOM.toDp() }
            Column(Modifier.verticalScroll(scroll).padding(top = top, bottom = 24.dp)) {
                PosePictures(
                    pose = pose,
                    photo = photo,
                    mirrored = mirrored,
                    room = room,
                    modifier = Modifier.onSizeChanged { pictureHeight = it.height },
                )
                Text(
                    pose.name,
                    Modifier.padding(start = Dimens.screen, end = Dimens.screen, top = if (photo == null) 20.dp else 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (pose.description.isNotBlank()) {
                    Text(
                        pose.description,
                        Modifier.padding(start = Dimens.screen, end = Dimens.screen, top = 8.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (pose.tips.isNotEmpty()) {
                    SectionTitle("How to do it", Modifier.padding(top = SECTION))
                    Steps(pose.tips)
                }
                SectionTitle("Where to put the phone", Modifier.padding(top = SECTION))
                PhonePlacement(pose.camera)
                if (state.similar.isNotEmpty()) {
                    SectionTitle("More like this", Modifier.padding(top = SECTION))
                    SimilarPoses(state.similar, onOpenPose)
                }
            }
        }
    }

    if (confirmDelete) {
        DeleteDialog(pose.name, onDismiss = { confirmDelete = false }) {
            confirmDelete = false
            onDelete()
        }
    }
}

/** What the name and the first line below the picture need, growing with the font size. */
private val NAME_ROOM = 96.sp

/** A section title is 48dp tall with its text centred, so this leaves about 32dp above the letters. */
private val SECTION = 20.dp

/**
 * Buttons that float on the picture. Once the picture has scrolled away, an ordinary bar with the pose's name. The
 * status bar's strip is always solid: a picture under the clock would make it unreadable in light or dark.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PoseTopBar(pose: PoseTemplate, scroll: ScrollState, pictureHeight: Int, onBack: () -> Unit, actions: @Composable (pictureGone: Boolean) -> Unit) {
    val barHeight = with(LocalDensity.current) { TopAppBarDefaults.TopAppBarExpandedHeight.roundToPx() }
    val solid by remember(pictureHeight, pose) { derivedStateOf { pictureHeight > 0 && scroll.value > pictureHeight - if (pose.isWide) 0 else barHeight } }
    val surface = MaterialTheme.colorScheme.surface
    val color by animateColorAsState(if (solid) surface else surface.copy(alpha = 0f), MaterialTheme.motionScheme.defaultEffectsSpec(), label = "bar")
    Column {
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(surface))
        TopAppBar(
            title = {
                if (solid) Text(pose.name, Modifier.clearAndSetSemantics {}, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            navigationIcon = {
                FilledTonalIconButton(
                    onBack,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(onPicture(), MaterialTheme.colorScheme.onSurface),
                ) { Sym(PoseitIcons.ArrowBack, "Back") }
            },
            actions = { actions(solid) },
            windowInsets = WindowInsets(0),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = color, scrolledContainerColor = color),
        )
    }
}

/** The container of a button on a picture, like [FavoriteButton]'s: readable on any of them, gone on the solid bar. */
@Composable
private fun onPicture(): Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)

@Composable
private fun FlipButton(mirrored: Boolean, onChange: (Boolean) -> Unit) {
    FilledTonalIconToggleButton(
        checked = mirrored,
        onCheckedChange = onChange,
        shapes = IconButtonDefaults.toggleableShapes(),
        colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
            containerColor = onPicture(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            checkedContainerColor = onPicture(),
            checkedContentColor = MaterialTheme.colorScheme.primary,
        ),
    ) { Sym(PoseitIcons.Flip, "Flip left and right") }
}

@Composable
private fun PoseMenu(pose: PoseTemplate, onEdit: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    fun choose(action: () -> Unit) {
        open = false
        action()
    }
    Box {
        FilledTonalIconButton(
            { open = true },
            shapes = IconButtonDefaults.shapes(),
            colors = IconButtonDefaults.filledTonalIconButtonColors(onPicture(), MaterialTheme.colorScheme.onSurface),
        ) { Sym(PoseitIcons.MoreVert, "More") }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            if (pose.isCustom) {
                DropdownMenuItem({ Text("Edit") }, { choose(onEdit) }, leadingIcon = { Sym(PoseitIcons.Edit, null) })
                DropdownMenuItem({ Text("Delete") }, { choose(onDelete) }, leadingIcon = { Sym(PoseitIcons.Delete, null) })
            } else {
                DropdownMenuItem({ Text("Edit a copy") }, { choose(onEdit) }, leadingIcon = { Sym(PoseitIcons.Edit, null) })
            }
        }
    }
}

/** The tips, one after the other, with numbers you can find again at a glance while you get into place. */
@Composable
private fun Steps(tips: List<String>) {
    Column(Modifier.padding(horizontal = Dimens.screen, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        tips.forEachIndexed { i, tip ->
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(40.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Box(contentAlignment = Alignment.Center) { Text("${i + 1}", style = MaterialTheme.typography.titleMedium) }
                }
                Spacer(Modifier.width(16.dp))
                Text(tip, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun PhonePlacement(camera: CameraAdvice) {
    Column(
        Modifier.padding(horizontal = Dimens.screen, vertical = 4.dp).clip(MaterialTheme.shapes.large),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        PlacementRow(PoseitIcons.Height, camera.height.label, camera.height.advice)
        PlacementRow(PoseitIcons.FramePerson, camera.shot.label, camera.shot.howTo)
        if (camera.landscape) PlacementRow(PoseitIcons.MobileLandscape, "Phone on its side") else PlacementRow(PoseitIcons.Mobile, "Phone upright")
        camera.note?.let { PlacementRow(PoseitIcons.Lightbulb, "Good to know", it) }
    }
}

private val ShotType.howTo: String
    get() = when (this) {
        ShotType.FULL_BODY -> "Step back until everything from head to toe is in the picture."
        ShotType.THREE_QUARTER -> "Show everything from the knees up."
        ShotType.HALF_BODY -> "Show everything from the waist up."
        ShotType.CLOSE_UP -> "Come close, so head and shoulders fill the picture."
    }

@Composable
private fun PlacementRow(@DrawableRes icon: Int, title: String, detail: String? = null) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
        supportingContent = if (detail != null) ({ Text(detail) }) else null,
        leadingContent = { Sym(icon, null, tint = MaterialTheme.colorScheme.primary) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    )
}

@Composable
private fun SimilarPoses(poses: List<PoseTemplate>, onOpenPose: (String) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = Dimens.screen), horizontalArrangement = Arrangement.spacedBy(Dimens.gutter)) {
        items(poses, key = { it.id }) { pose ->
            PoseCard(pose, { onOpenPose(pose.id) }, Modifier.width(SIMILAR_HEIGHT * pose.rowAspect), aspect = pose.rowAspect)
        }
    }
}

private val SIMILAR_HEIGHT = 192.dp

@Composable
private fun DeleteDialog(name: String, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete this pose?") },
        text = { Text("“$name” goes from My poses for good. Photos you took with it stay.") },
        confirmButton = {
            TextButton(onDelete, shapes = ButtonDefaults.shapes(), colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text("Delete")
            }
        },
        dismissButton = { TextButton(onDismiss, shapes = ButtonDefaults.shapes()) { Text("Cancel") } },
    )
}
