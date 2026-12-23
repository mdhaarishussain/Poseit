package com.poseit.app.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.poseit.app.appContainer
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.ui.components.CameraButton
import com.poseit.app.ui.components.EmptyState
import com.poseit.app.ui.components.PoseImage
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.SectionTitle
import com.poseit.app.ui.components.ShowMessage
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.components.usableHeight
import com.poseit.app.ui.theme.Dimens

/**
 * Poses, the home of the app: a few poses for today, then all of them.
 *
 * @param onOpenPose opens a pose's page
 * @param onOpenCamera opens the camera with a pose, or with none
 * @param message a one-off confirmation from the screen that just closed ("Pose deleted"); call [onMessageShown] once shown
 */
@Composable
fun LibraryScreen(
    onOpenPose: (String) -> Unit,
    onOpenCamera: (String?) -> Unit,
    onOpenSettings: () -> Unit,
    message: String? = null,
    onMessageShown: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    val context = LocalContext.current.applicationContext
    val vm: LibraryViewModel = viewModel(
        factory = viewModelFactory { initializer { LibraryViewModel(context.appContainer.poseRepository, savedState = createSavedStateHandle()) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    ShowMessage(message, snackbar, onMessageShown)
    LibraryContent(
        state = state,
        query = vm.query,
        onQueryChange = vm::onQueryChange,
        onFilterChange = vm::onFilterChange,
        onClearFilters = vm::clearFilters,
        onToggleFavorite = vm::toggleFavorite,
        onOpenPose = onOpenPose,
        onOpenCamera = { onOpenCamera(null) },
        onOpenSettings = onOpenSettings,
        snackbar = snackbar,
        bottomBar = bottomBar,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryContent(
    state: LibraryUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onFilterChange: (LibraryFilter) -> Unit,
    onClearFilters: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenPose: (String) -> Unit,
    onOpenCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    bottomBar: @Composable () -> Unit = {},
) {
    val filter = state.filter
    val grid = rememberLazyGridState()
    val columns = poseColumns()
    val poses = remember(state.poses, columns) { LibraryFiltering.inRows(state.poses, columns) }
    var searching by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val browsing = !searching && !filter.showsResults
    // One or two pictures would look lost in a row of their own.
    val top = TopSizes.of(usableHeight(), state.recent.size >= 3)
    val today = state.today.takeIf { browsing }.orEmpty()
    val recent = state.recent.takeIf { browsing && top.recent }.orEmpty()
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    fun closeSearch() {
        searching = false
        onQueryChange("")
    }
    BackHandler(enabled = searching, onBack = ::closeSearch)

    // Other poses in the grid: start at their first row. For another category that is right under the chips, which stay
    // where the finger is; for a search or filter, the top.
    var shownFor by remember { mutableStateOf(filter) }
    LaunchedEffect(filter) {
        if (filter == shownFor) return@LaunchedEffect
        val otherCategory = browsing && filter.category != shownFor.category
        shownFor = filter
        if (otherCategory) {
            grid.animateScrollToItem(listOf(today, recent).count { it.isNotEmpty() })
        } else {
            bar.state.heightOffset = 0f
            grid.scrollToItem(0)
        }
    }

    Scaffold(
        modifier = if (searching) Modifier else Modifier.nestedScroll(bar.nestedScrollConnection),
        topBar = {
            if (searching) {
                PoseSearchBar(query, onQueryChange, onClose = ::closeSearch)
            } else {
                LibraryTopBar(
                    bar,
                    onSearch = {
                        // A search is for all poses, so it starts without a category or filters.
                        onFilterChange(LibraryFilter())
                        searching = true
                    },
                    onOpenSettings = onOpenSettings,
                )
            }
        },
        bottomBar = bottomBar,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = { if (!searching && !state.loading) CameraButton(grid, onOpenCamera, room = top.roomForCameraText) },
    ) { pad ->
        if (state.loading) return@Scaffold
        PoseGrid(grid, columns, pad) {
            if (today.isNotEmpty()) {
                fullWidth("today") {
                    Column(Modifier.bleed()) {
                        SectionTitle(if (state.recent.isEmpty()) "Easy to start with" else "For today")
                        TodayCarousel(today, top.carousel, top.names, onOpenPose)
                    }
                }
            }
            if (recent.isNotEmpty()) {
                fullWidth("recent") {
                    Column(Modifier.bleed()) {
                        SectionTitle("Used recently")
                        RecentRow(recent, onOpenPose)
                    }
                }
            }
            if (!searching) {
                stickyHeader(key = "categories", contentType = "categories") {
                    CategoryRow(
                        filter = filter,
                        categories = state.categories,
                        onFilterChange = onFilterChange,
                        onOpenFilters = { choosing = true },
                        modifier = Modifier.bleed(),
                    )
                }
            }
            if (filter.showsResults && poses.isNotEmpty()) {
                fullWidth("count") {
                    ResultCount(poses.size, onClear = { onFilterChange(LibraryFilter(category = filter.category)) }.takeIf { filter.sheetCount > 0 })
                }
            }
            poseItems(poses, state.favorites, onOpenPose, onToggleFavorite)
            if (poses.isEmpty()) {
                fullWidth("empty") {
                    val searched = filter.query.isNotBlank()
                    EmptyState(
                        icon = PoseitIcons.Search,
                        title = "No poses match",
                        body = if (searched) "Nothing found for “${filter.query.trim()}”. Try another word." else "Try it with fewer filters.",
                        action = { Button(onClearFilters, shapes = ButtonDefaults.shapes()) { Text(if (searched) "Clear search" else "Clear filters") } },
                    )
                }
            }
        }
    }

    if (choosing) {
        FilterSheet(state, onFilterChange, onDismiss = { choosing = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryTopBar(scroll: TopAppBarScrollBehavior, onSearch: () -> Unit, onOpenSettings: () -> Unit) {
    LargeFlexibleTopAppBar(
        title = { Text("Poses") },
        actions = {
            IconButton(onSearch, shapes = IconButtonDefaults.shapes()) { Sym(PoseitIcons.Search, "Search poses") }
            IconButton(onOpenSettings, shapes = IconButtonDefaults.shapes()) { Sym(PoseitIcons.Settings, "Settings") }
        },
        // The category chips stick to the bar: one surface for both.
        colors = TopAppBarDefaults.topAppBarColors(scrolledContainerColor = MaterialTheme.colorScheme.surface),
        scrollBehavior = scroll,
    )
}

/**
 * What fits above the category chips: on the first screen they and the first poses of the grid should be in sight, and the
 * camera button should cover neither the chips nor a heart.
 *
 * @property carousel how tall today's pictures are
 * @property names whether each has its name under it, which takes a picture wide enough for one
 * @property recent whether there is a row of recently used poses. A short phone has no space for it
 */
internal data class TopSizes(val carousel: Dp, val names: Boolean, val recent: Boolean, val roomForCameraText: Boolean) {
    companion object {
        /** @param height of the window without the system bars */
        fun of(height: Dp, wantsRecent: Boolean): TopSizes {
            // Less the top bar, the navigation bar, and the camera button with the space below it.
            val free = height - 120.dp - 64.dp - 72.dp
            // Less the heading, the chips, the space between them all and, on top of that, the names or the recent row.
            val picturesOnly = free - 116.dp
            val withNames = picturesOnly - 32.dp
            val withRecent = picturesOnly - 64.dp - RECENT_HEIGHT
            return when {
                wantsRecent && withRecent >= 176.dp -> TopSizes(withRecent.coerceAtMost(224.dp), names = false, recent = true, roomForCameraText = false)
                withNames < 232.dp -> TopSizes(picturesOnly.coerceAtLeast(160.dp), names = false, recent = false, roomForCameraText = false)
                else -> {
                    val carousel = withNames.coerceAtMost(260.dp)
                    // In words the button reaches as far as the heart of the right card, so only where that lies above it.
                    TopSizes(carousel, names = true, recent = false, roomForCameraText = free >= carousel + 200.dp)
                }
            }
        }
    }
}

private val RECENT_HEIGHT = 80.dp

/** One pose large, the next ones peeking in; with [names], the name under the large one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodayCarousel(poses: List<PoseTemplate>, height: Dp, names: Boolean, onOpenPose: (String) -> Unit) {
    // Three quarters as wide as tall, so the large one shows everybody from head to feet.
    HorizontalMultiBrowseCarousel(
        state = rememberCarouselState { poses.size },
        preferredItemWidth = height * 3 / 4,
        itemSpacing = 8.dp,
        contentPadding = PaddingValues(horizontal = Dimens.screen),
    ) { i ->
        val pose = poses[i]
        Column {
            PoseImage(
                pose,
                Modifier
                    .height(height)
                    .maskClip(MaterialTheme.shapes.extraLarge)
                    .clickable { onOpenPose(pose.id) }
                    .semantics { contentDescription = pose.name },
                label = null,
            )
            if (names) {
                Text(
                    pose.name,
                    Modifier
                        .padding(start = 4.dp, top = 8.dp, bottom = 8.dp)
                        // Stays at the visible edge of its picture and fades as the picture gets too narrow for it.
                        .graphicsLayer {
                            val info = carouselItemDrawInfo
                            translationX = info.maskRect.left
                            alpha = if (info.maxSize > 0f) ((info.size / info.maxSize - 0.7f) / 0.3f).coerceIn(0f, 1f) else 1f
                        }
                        .clearAndSetSemantics {},
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Small pictures only: these poses are known by sight. */
@Composable
private fun RecentRow(poses: List<PoseTemplate>, onOpenPose: (String) -> Unit) {
    LazyRow(
        Modifier.padding(bottom = 8.dp),
        contentPadding = PaddingValues(horizontal = Dimens.screen),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(poses, key = { it.id }) { pose ->
            PoseImage(
                pose,
                Modifier
                    .height(RECENT_HEIGHT)
                    .aspectRatio(pose.rowAspect)
                    .clip(MaterialTheme.shapes.large)
                    .clickable { onOpenPose(pose.id) }
                    .semantics { contentDescription = pose.name },
                label = null,
            )
        }
    }
}

internal fun LazyGridScope.fullWidth(key: String, content: @Composable LazyGridItemScope.() -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = key, content = content)
