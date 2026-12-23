package com.poseit.app.ui.gallery

import android.net.Uri
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.poseit.app.data.SavedPhoto
import com.poseit.app.ui.components.BackButton
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.PopupMenu
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.PoseitDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * One photo at a time on black: swipe to the next, pinch or double-tap to zoom, tap to put the bars away. Zooming in
 * puts them away too.
 *
 * @param current the photo to show; [onCurrentChange] follows the swipes
 * @param photoModifier moves the photo while the viewer opens and closes; [restModifier] fades the black and the bars
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhotoViewer(
    photos: List<SavedPhoto>,
    current: Uri?,
    onCurrentChange: (Uri) -> Unit,
    snackbar: SnackbarHostState,
    onClose: () -> Unit,
    onShare: (SavedPhoto) -> Unit,
    onDelete: (SavedPhoto) -> Unit,
    onOpenElsewhere: (SavedPhoto) -> Unit,
    modifier: Modifier = Modifier,
    photoModifier: Modifier = Modifier,
    restModifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(photos)
    val pager = rememberPagerState(photos.indexOfFirst { it.uri == current }.coerceAtLeast(0)) { latest.size }
    var barsWanted by rememberSaveable { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    val backProgress = remember { Animatable(0f) }
    val leaving by remember { derivedStateOf { backProgress.value > 0f } }
    val shown = photos.getOrNull(pager.currentPage.coerceAtMost(photos.lastIndex))

    // The photo on screen decides what "current" is, except when current is set from outside (Undo).
    LaunchedEffect(pager) {
        snapshotFlow { latest.getOrNull(pager.settledPage)?.uri }.filterNotNull().collect(onCurrentChange)
    }
    LaunchedEffect(current, photos) {
        val page = photos.indexOfFirst { it.uri == current }
        if (page >= 0 && page != pager.settledPage && !pager.isScrollInProgress) pager.scrollToPage(page)
    }
    PredictiveBackHandler { progress ->
        try {
            progress.collect { backProgress.snapTo(it.progress) }
            onClose()
        } catch (e: CancellationException) {
            scope.launch { backProgress.animateTo(0f) }
            throw e
        }
    }

    PoseitDarkTheme {
        val bars = barsWanted && !leaving
        val fast = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val slide = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
        Box(modifier.fillMaxSize()) {
            // The back gesture lets the grid show through before it is finished.
            Box(restModifier.fillMaxSize().graphicsLayer { alpha = 1f - 0.6f * backProgress.value }.background(MaterialTheme.colorScheme.scrim))
            HorizontalPager(
                state = pager,
                key = { latest.getOrNull(it)?.uri?.toString() ?: it },
                userScrollEnabled = !zoomed,
                pageSpacing = 16.dp,
                modifier = photoModifier.fillMaxSize().graphicsLayer {
                    scaleX = 1f - 0.1f * backProgress.value
                    scaleY = scaleX
                },
            ) { page ->
                val photo = photos.getOrNull(page) ?: return@HorizontalPager
                val settled = page == pager.settledPage
                ZoomableImage(
                    model = photo.uri,
                    placeholderKey = thumbnailKey(photo),
                    contentDescription = photoDescription(context, photo) + ", ${page + 1} of ${photos.size}",
                    resetKey = settled,
                    onZoomChanged = {
                        if (page == pager.currentPage && it != zoomed) {
                            zoomed = it
                            barsWanted = !it
                        }
                    },
                    onTap = { barsWanted = !barsWanted },
                )
            }
            AnimatedVisibility(bars, restModifier.align(Alignment.TopCenter), enter = fadeIn(fast), exit = fadeOut(fast)) {
                TopAppBar(
                    title = { Text(shown?.let { dayLabel(it.dateTakenMillis) }.orEmpty(), maxLines = 1) },
                    subtitle = { Text(shown?.let { timeLabel(context, it.dateTakenMillis) }.orEmpty()) },
                    navigationIcon = { BackButton(onClose) },
                    // See-through, so a tall photo or a zoomed one is not cut by a bar.
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)),
                )
            }
            Column(
                restModifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SnackbarHost(snackbar)
                AnimatedVisibility(
                    bars && shown != null,
                    enter = fadeIn(fast) + slideInVertically(slide) { it },
                    exit = fadeOut(fast) + slideOutVertically(slide) { it },
                ) {
                    PhotoActions(
                        enabled = true,
                        onShare = { shown?.let(onShare) },
                        onDelete = { shown?.let(onDelete) },
                        modifier = Modifier.padding(bottom = 16.dp),
                        onOpenElsewhere = { shown?.let(onOpenElsewhere) },
                    )
                }
            }
        }
    }
}

/**
 * The floating bar with what you can do with a photo, or with the picked ones. Sharing is the one people come for.
 *
 * @param onOpenElsewhere null leaves the menu out
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PhotoActions(
    enabled: Boolean,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenElsewhere: (() -> Unit)? = null,
) {
    HorizontalFloatingToolbar(expanded = true, modifier = modifier) {
        val centred = Modifier.align(Alignment.CenterVertically)
        IconButton(onDelete, shapes = IconButtonDefaults.shapes(), enabled = enabled, modifier = centred) { Sym(PoseitIcons.Delete, "Delete") }
        Button(onShare, shapes = ButtonDefaults.shapes(), enabled = enabled, modifier = centred.padding(horizontal = 4.dp)) {
            Sym(PoseitIcons.Share, null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text("Share")
        }
        if (onOpenElsewhere != null) MoreMenu(onOpenElsewhere, centred)
    }
}

@Composable
private fun MoreMenu(onOpenElsewhere: () -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton({ open = true }, shapes = IconButtonDefaults.shapes()) { Sym(PoseitIcons.MoreVert, "More") }
        PopupMenu(open, onDismiss = { open = false }, gap = (-16).dp) {
            DropdownMenuItem(
                text = { Text("Open in gallery app") },
                onClick = {
                    open = false
                    onOpenElsewhere()
                },
                leadingIcon = { Sym(PoseitIcons.OpenInNew, null) },
            )
        }
    }
}
