package com.poseit.app.ui.gallery

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poseit.app.appContainer
import com.poseit.app.data.PhotoRepository
import com.poseit.app.data.SavedPhoto
import com.poseit.app.ui.components.BackButton
import com.poseit.app.ui.components.EmptyState
import com.poseit.app.ui.components.Loading
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens
import com.poseit.app.ui.theme.PoseitDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the phone lets Poseit see of its own photos. */
private enum class PhotoAccess {
    ALL,

    /** Android 10 to 12 without the permission: only what this install took, not what an earlier one did. */
    SOME,

    /** Android 9 and older without the permission. */
    NONE,
}

private fun PhotoRepository.access(): PhotoAccess = when {
    !needsReadPermission() -> PhotoAccess.ALL
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> PhotoAccess.SOME
    else -> PhotoAccess.NONE
}

/**
 * The photos taken with Poseit: a grid by day, picking several to share or delete, and the viewer, which opens over it.
 *
 * @param onBack shows a back arrow (opened from the camera); null for the Photos tab, which has [bottomBar] instead
 */
@Composable
fun GalleryScreen(onOpenCamera: () -> Unit, onBack: (() -> Unit)? = null, bottomBar: @Composable () -> Unit = {}) {
    val context = LocalContext.current
    val repository = remember(context) { context.appContainer.photoRepository }
    val viewModel: GalleryViewModel = viewModel { GalleryViewModel(repository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val grid = rememberLazyGridState()
    val days = remember(state.photos) { groupByDay(state.photos) }

    var viewing by rememberSaveable { mutableStateOf<Uri?>(null) }
    var viewerOpen by rememberSaveable { mutableStateOf(false) }
    var zoom by remember { mutableStateOf(TileZoom.Centre) }
    var confirmDelete by remember { mutableStateOf<List<SavedPhoto>?>(null) }

    fun tell(text: String) {
        // Its own coroutine: a visible message must not hold up what comes after it.
        scope.launch { snackbar.showSnackbar(text) }
    }

    fun open(intent: Intent, ifNothingCan: String) = try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        tell(ifNothingCan)
    }

    fun share(photos: List<SavedPhoto>) = open(repository.shareIntent(photos.map { it.uri }), "No app on this phone can share photos")

    // One question in every case: the system's own, or ours.
    fun askToDelete(photos: List<SavedPhoto>) {
        if (viewModel.systemAsksFor(photos)) viewModel.delete(photos) else confirmDelete = photos
    }

    // ---- seeing the photos (a permission only on Android 12 and older) ----------------------------------------------
    var access by remember { mutableStateOf(repository.access()) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        access = repository.access()
        viewModel.refresh()
    }
    fun allowAccess() {
        val name = repository.readPermission ?: return
        if (asked && context.findActivity()?.shouldShowRequestPermissionRationale(name) == false) {
            // Refused for good: the system won't ask again, only its settings help.
            open(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                "Open your phone's settings, then Apps, Poseit, to allow photo access",
            )
        } else {
            asked = true
            permission.launch(name)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = repository.access()
        viewModel.refresh()
    }

    // ---- deleting ---------------------------------------------------------------------------------------------------
    val systemQuestion = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.onSystemAnswer(allowed = it.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is GalleryEvent.Message -> tell(event.text)
                is GalleryEvent.AskSystem -> try {
                    systemQuestion.launch(IntentSenderRequest.Builder(event.question).build())
                } catch (_: ActivityNotFoundException) {
                    viewModel.onSystemAnswer(allowed = false)
                }
                is GalleryEvent.OfferUndo -> scope.launch {
                    // Only the latest can be undone; the one before is finished by its message going away.
                    snackbar.currentSnackbarData?.dismiss()
                    var undo = false
                    try {
                        undo = snackbar.showSnackbar(deletedMessage(event.photos.size), "Undo", duration = SnackbarDuration.Long) ==
                            SnackbarResult.ActionPerformed
                    } finally {
                        if (undo) viewModel.undoDelete(event.photos) else viewModel.finishDelete(event.photos)
                    }
                    if (undo && viewerOpen) viewing = event.photos.first().uri
                }
            }
        }
    }

    // ---- the viewer grows out of the photo's tile and goes back into it ---------------------------------------------
    val edge = with(LocalDensity.current) { Dimens.screen.toPx() }
    fun openViewer(photo: SavedPhoto) {
        viewing = photo.uri
        zoom = grid.zoomTo(photo.uri, edge)
        viewerOpen = true
    }
    fun closeViewer() {
        zoom = grid.zoomTo(viewing, edge)
        viewerOpen = false
    }
    LaunchedEffect(viewing, days) {
        // Keeps the tile of the photo in the viewer on screen underneath.
        val index = viewing?.let { gridIndexOf(days, it) } ?: -1
        if (viewerOpen && index >= 0 && grid.layoutInfo.visibleItemsInfo.none { it.index == index }) grid.scrollToItem(index)
    }
    LaunchedEffect(viewerOpen, state.photos.isEmpty(), state.loading) {
        if (viewerOpen && !state.loading && state.photos.isEmpty()) viewerOpen = false
    }
    BackHandler(enabled = state.selection != null, onBack = viewModel::endSelection)

    Box(Modifier.fillMaxSize()) {
        PhotosPage(
            state = state,
            days = days,
            grid = grid,
            access = access,
            snackbar = snackbar.takeUnless { viewerOpen },
            viewModel = viewModel,
            onOpenCamera = onOpenCamera,
            onOpenPhoto = ::openViewer,
            onShare = ::share,
            onDelete = ::askToDelete,
            onAllowAccess = ::allowAccess,
            onBack = onBack,
            bottomBar = bottomBar,
            modifier = if (viewerOpen) Modifier.clearAndSetSemantics {} else Modifier,
        )
        val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val grow = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        AnimatedVisibility(viewerOpen && state.photos.isNotEmpty(), enter = EnterTransition.None, exit = ExitTransition.None) {
            PhotoViewer(
                photos = state.photos,
                current = viewing,
                onCurrentChange = { viewing = it },
                snackbar = snackbar,
                onClose = ::closeViewer,
                onShare = { share(listOf(it)) },
                onDelete = { askToDelete(listOf(it)) },
                onOpenElsewhere = { open(repository.viewIntent(it.uri), "No gallery app on this phone") },
                // Exactly over its tile at the start and the end, so it needs no fade there.
                photoModifier = Modifier.animateEnterExit(
                    enter = scaleIn(grow, zoom.scale, zoom.origin) + if (zoom.fromTile) EnterTransition.None else fadeIn(fade),
                    exit = scaleOut(grow, zoom.scale, zoom.origin) + if (zoom.fromTile) ExitTransition.None else fadeOut(fade),
                ),
                restModifier = Modifier.animateEnterExit(enter = fadeIn(fade), exit = fadeOut(fade)),
            )
        }
    }

    confirmDelete?.let { photos ->
        val dialog = @Composable {
            DeleteDialog(
                count = photos.size,
                onDismiss = { confirmDelete = null },
                onDelete = {
                    confirmDelete = null
                    viewModel.delete(photos)
                },
            )
        }
        if (viewerOpen) PoseitDarkTheme(dialog) else dialog()
    }
}

/** Everything under the viewer. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PhotosPage(
    state: GalleryUiState,
    days: List<PhotoDay>,
    grid: LazyGridState,
    access: PhotoAccess,
    snackbar: SnackbarHostState?,
    viewModel: GalleryViewModel,
    onOpenCamera: () -> Unit,
    onOpenPhoto: (SavedPhoto) -> Unit,
    onShare: (List<SavedPhoto>) -> Unit,
    onDelete: (List<SavedPhoto>) -> Unit,
    onAllowAccess: () -> Unit,
    onBack: (() -> Unit)?,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val picked = state.selection
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val onTab = onBack == null
    val hasPhotos = state.photos.isNotEmpty()
    val atRest by remember(grid) { derivedStateOf { grid.firstVisibleItemIndex == 0 || grid.lastScrolledBackward } }

    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    when {
                        picked == null -> Text("Photos")
                        picked.isEmpty() -> Text("Select photos")
                        else -> Text("${picked.size} selected", Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                },
                navigationIcon = {
                    when {
                        picked != null -> IconButton(viewModel::endSelection, shapes = IconButtonDefaults.shapes()) { Sym(PoseitIcons.Close, "Stop selecting") }
                        onBack != null -> BackButton(onBack)
                    }
                },
                actions = {
                    if (picked == null && hasPhotos) {
                        IconButton({ viewModel.startSelection() }, shapes = IconButtonDefaults.shapes()) { Sym(PoseitIcons.CheckCircle, "Select photos") }
                    }
                },
                scrollBehavior = scroll,
            )
        },
        bottomBar = bottomBar,
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
        floatingActionButtonPosition = if (picked == null) FabPosition.End else FabPosition.Center,
        floatingActionButton = {
            val slide = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
            AnimatedContent(
                targetState = picked != null,
                transitionSpec = { (fadeIn() + slideInVertically(slide) { it / 2 }).togetherWith(ExitTransition.None) },
                label = "bottom action",
            ) { selecting ->
                if (selecting) {
                    PhotoActions(
                        enabled = !picked.isNullOrEmpty(),
                        onShare = { onShare(state.selected) },
                        onDelete = { onDelete(state.selected) },
                    )
                } else if (onTab && hasPhotos) {
                    ExtendedFloatingActionButton(
                        text = { Text("Camera") },
                        icon = { Sym(PoseitIcons.PhotoCameraFill, if (atRest) null else "Open camera") },
                        onClick = onOpenCamera,
                        expanded = atRest,
                    )
                }
            }
        },
    ) { padding ->
        when {
            hasPhotos -> PhotoGrid(
                days = days,
                selection = picked,
                state = grid,
                contentPadding = PaddingValues(
                    start = Dimens.screen,
                    end = Dimens.screen,
                    top = padding.calculateTopPadding(),
                    // The last photos scroll clear of the floating button or bar.
                    bottom = padding.calculateBottomPadding() + if (onTab || picked != null) 96.dp else 16.dp,
                ),
                onOpen = onOpenPhoto,
                onStartSelection = viewModel::startSelection,
                onToggle = viewModel::toggle,
                onToggleDay = { viewModel.toggleAll(it.photos) },
                footer = if (access == PhotoAccess.SOME) ({ OlderPhotos(onAllowAccess) }) else null,
            )
            state.loading -> Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { LateLoading() }
            else -> NoPhotos(state.failed, access, onOpenCamera, onAllowAccess, viewModel::refresh, Modifier.padding(padding))
        }
    }
}

/** The loading sign, only when the photos take longer than a moment. */
@Composable
private fun LateLoading() {
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(400)
        late = true
    }
    if (late) Loading()
}

@Composable
private fun NoPhotos(
    failed: Boolean,
    access: PhotoAccess,
    onOpenCamera: () -> Unit,
    onAllowAccess: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        when {
            access == PhotoAccess.NONE -> EmptyState(
                PoseitIcons.PhotoLibrary,
                "Let Poseit see your photos",
                "Poseit shows only the photos you took with it. They stay on this phone.",
            ) { Button(onAllowAccess) { Text("Allow access") } }
            failed -> EmptyState(
                PoseitIcons.Error,
                "Your photos didn't load",
                "They are safe in your phone's gallery.",
            ) { Button(onRetry) { Text("Try again") } }
            else -> EmptyState(
                PoseitIcons.PhotoLibrary,
                "No photos yet",
                "The photos you take with Poseit show up here, and in your phone's gallery.",
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(onOpenCamera) { Text("Open camera") }
                    if (access == PhotoAccess.SOME) TextButton(onAllowAccess) { Text("Find older photos") }
                }
            }
        }
    }
}

/** At the end of the grid, where the photos from an earlier install would be. */
@Composable
private fun OlderPhotos(onAllowAccess: () -> Unit) {
    Column(Modifier.padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Had Poseit on this phone before? Allow photo access to see those photos too.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onAllowAccess) { Text("Allow access") }
    }
}

@Composable
private fun DeleteDialog(count: Int, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Sym(PoseitIcons.Delete, null) },
        title = { Text(if (count == 1) "Delete this photo?" else "Delete ${photoCount(count)}?") },
        text = { Text(if (count == 1) "It also disappears from your gallery." else "They also disappear from your gallery.") },
        confirmButton = {
            Button(
                onDelete,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            ) { Text("Delete") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
