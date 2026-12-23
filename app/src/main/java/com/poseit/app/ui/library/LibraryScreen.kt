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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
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
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens

/**
 * Poses, the home of the app: a few poses for today, then all of them.
 *
 * @param onOpenPose opens a pose's page
 * @param onOpenCamera opens the camera with a pose, or with none
 */
@Composable
fun LibraryScreen(
    onOpenPose: (String) -> Unit,
    onOpenCamera: (String?) -> Unit,
    onOpenSettings: () -> Unit,
    bottomBar: @Composable () -> Unit = {},
) {
    val context = LocalContext.current.applicationContext
    val vm: LibraryViewModel = viewModel(
        factory = viewModelFactory { initializer { LibraryViewModel(context.appContainer.poseRepository, savedState = createSavedStateHandle()) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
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
    bottomBar: @Composable () -> Unit = {},
) {
    val filter = state.filter
    val grid = rememberLazyGridState()
    val columns = poseColumns()
    val poses = remember(state.poses, columns) { LibraryFiltering.inRows(state.poses, columns) }
    var searching by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val browsing = !searching && !filter.showsResults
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
            grid.animateScrollToItem(listOf(state.today, state.recent).count { it.isNotEmpty() })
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
                LibraryTopBar(bar, onSearch = { searching = true }, onOpenSettings = onOpenSettings)
            }
        },
        bottomBar = bottomBar,
        floatingActionButton = { if (!searching && !state.loading) CameraButton(grid, onOpenCamera) },
    ) { pad ->
        if (state.loading) return@Scaffold
        PoseGrid(grid, columns, pad) {
            if (browsing) {
                if (state.today.isNotEmpty()) {
                    fullWidth("today") {
                        Column(Modifier.bleed()) {
                            SectionTitle(if (state.recent.isEmpty()) "Easy to start with" else "For today")
                            TodayCarousel(state.today, onOpenPose)
                        }
                    }
                }
                if (state.recent.isNotEmpty()) {
                    fullWidth("recent") {
                        Column(Modifier.bleed()) {
                            SectionTitle("Used recently")
                            RecentRow(state.recent, onOpenPose)
                        }
                    }
                }
            }
            stickyHeader(key = "categories", contentType = "categories") {
                CategoryRow(
                    filter = filter,
                    categories = state.categories,
                    onFilterChange = onFilterChange,
                    onOpenFilters = { choosing = true },
                    modifier = Modifier.bleed(),
                )
            }
            if (filter.showsResults && poses.isNotEmpty()) {
                fullWidth("count") {
                    ResultCount(poses.size, onClear = { onFilterChange(LibraryFilter(category = filter.category)) }.takeIf { filter.sheetCount > 0 })
                }
            }
            poseItems(poses, state.favorites, onOpenPose, onToggleFavorite)
            if (poses.isEmpty()) {
                fullWidth("empty") {
                    val filtered = filter.category != null || filter.sheetCount > 0
                    EmptyState(
                        icon = PoseitIcons.Search,
                        title = "No poses match",
                        body = if (filter.query.isBlank()) "Try it with fewer filters." else "Nothing found for “${filter.query.trim()}”. Try another word.",
                        action = { Button(onClearFilters, shapes = ButtonDefaults.shapes()) { Text(if (filtered) "Clear filters" else "Clear search") } },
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

/** One pose large, the next ones peeking in; the name under the large one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodayCarousel(poses: List<PoseTemplate>, onOpenPose: (String) -> Unit) {
    // Three quarters as wide as tall, so the large one shows everybody from head to feet. Lower on a short phone, where
    // the chips below should be on the first screen too, clear of the camera button.
    val height = if (LocalConfiguration.current.screenHeightDp < 700) 172.dp else 272.dp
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

/** Small pictures only: these poses are known by sight. */
@Composable
private fun RecentRow(poses: List<PoseTemplate>, onOpenPose: (String) -> Unit) {
    LazyRow(
        Modifier.padding(bottom = 12.dp),
        contentPadding = PaddingValues(horizontal = Dimens.screen),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(poses, key = { it.id }) { pose ->
            PoseImage(
                pose,
                Modifier
                    .height(104.dp)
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
