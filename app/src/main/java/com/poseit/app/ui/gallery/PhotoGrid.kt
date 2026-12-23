package com.poseit.app.ui.gallery

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.poseit.app.data.SavedPhoto
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import kotlin.math.min

private const val COLUMNS = 3
private val Gap = 2.dp

/**
 * The photos, newest first, a block per day under its heading. Photos are 3:4 like the camera, so the whole person
 * shows. A tap opens a photo; a long press starts picking several, and from then on a tap picks.
 *
 * @param selection the picked photos, null while nothing is being picked
 * @param footer a last, full-width item
 */
@Composable
internal fun PhotoGrid(
    days: List<PhotoDay>,
    selection: Set<Uri>?,
    state: LazyGridState,
    contentPadding: PaddingValues,
    onOpen: (SavedPhoto) -> Unit,
    onStartSelection: (SavedPhoto) -> Unit,
    onToggle: (SavedPhoto) -> Unit,
    onToggleDay: (PhotoDay) -> Unit,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null,
) {
    val haptics = LocalHapticFeedback.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = modifier.fillMaxSize(),
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(Gap),
        verticalArrangement = Arrangement.spacedBy(Gap),
    ) {
        days.forEachIndexed { index, day ->
            item(key = day.key, span = { GridItemSpan(maxLineSpan) }, contentType = "day") {
                DayHeading(day, selection, onToggleDay, Modifier.padding(top = if (index == 0) 0.dp else 16.dp))
            }
            itemsIndexed(day.photos, key = { _, photo -> photo.uri.toString() }, contentType = { _, _ -> "photo" }) { i, photo ->
                PhotoTile(
                    photo = photo,
                    day = day.label,
                    corners = tileCorners(i, day.photos.size),
                    picked = selection?.contains(photo.uri),
                    onClick = { if (selection == null) onOpen(photo) else onToggle(photo) },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (selection == null) onStartSelection(photo) else onToggle(photo)
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }
        if (footer != null) item(key = "footer", span = { GridItemSpan(maxLineSpan) }, contentType = "footer") { footer() }
    }
}

@Composable
private fun DayHeading(day: PhotoDay, selection: Set<Uri>?, onToggleDay: (PhotoDay) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(day.label, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        if (selection != null) {
            val all = day.photos.all { it.uri in selection }
            TextButton({ onToggleDay(day) }) { Text(if (all) "Select none" else "Select all") }
        }
    }
}

/** @param picked null while nothing is being picked */
@Composable
private fun PhotoTile(
    photo: SavedPhoto,
    day: String,
    corners: TileCorners,
    picked: Boolean?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val outer = MaterialTheme.shapes.large
    val inner = MaterialTheme.shapes.extraSmall
    val shape = remember(corners, outer, inner) {
        RoundedCornerShape(
            topStart = (if (corners.topStart) outer else inner).topStart,
            topEnd = (if (corners.topEnd) outer else inner).topEnd,
            bottomEnd = (if (corners.bottomEnd) outer else inner).bottomEnd,
            bottomStart = (if (corners.bottomStart) outer else inner).bottomStart,
        )
    }
    // A picked photo steps back from its frame.
    val scale by animateFloatAsState(if (picked == true) 0.84f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "picked")
    val request = remember(photo.uri) {
        ImageRequest.Builder(context).data(photo.uri).memoryCacheKey(thumbnailKey(photo)).crossfade(true).build()
    }
    Box(
        modifier
            .aspectRatio(3f / 4f)
            .clip(shape)
            .background(if (picked == true) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
            .combinedClickable(
                onClickLabel = if (picked == null) "Open" else null,
                onLongClickLabel = if (picked == null) "Select" else null,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics { if (picked != null) selected = picked },
    ) {
        AsyncImage(
            model = request,
            contentDescription = remember(photo, day) { photoDescription(context, photo, day) },
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                if (scale < 1f) {
                    this.shape = outer
                    clip = true
                }
            },
        )
        if (picked != null) PickMark(picked, Modifier.align(Alignment.TopStart).padding(6.dp))
    }
}

/** The round tick box of a photo while several are being picked, readable on any picture. */
@Composable
private fun PickMark(picked: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.size(24.dp).background(if (picked) colors.surface else colors.surface.copy(alpha = 0.72f), CircleShape)) {
        Sym(
            if (picked) PoseitIcons.CheckCircleFill else PoseitIcons.Circle,
            label = null,
            tint = if (picked) colors.primary else colors.onSurface,
        )
    }
}

/** The key of a photo's grid picture in the image cache, which the viewer shows until the large one is ready. */
internal fun thumbnailKey(photo: SavedPhoto): String = "thumbnail:${photo.uri}"

/** Which corners of a photo are corners of its day's block, and so get the large radius. */
internal data class TileCorners(val topStart: Boolean, val topEnd: Boolean, val bottomEnd: Boolean, val bottomStart: Boolean)

/** The corners of photo [index] of [count] in rows of [columns], the last of which may be short. */
internal fun tileCorners(index: Int, count: Int, columns: Int = COLUMNS): TileCorners {
    val column = index % columns
    val nothingBelow = index + columns >= count
    return TileCorners(
        topStart = index == 0,
        topEnd = index == min(columns, count) - 1,
        bottomEnd = nothingBelow && (column == columns - 1 || index == count - 1),
        bottomStart = nothingBelow && column == 0,
    )
}

/** The position of photo [uri] among the grid's items, headings included; -1 when it is not there. */
internal fun gridIndexOf(days: List<PhotoDay>, uri: Uri): Int {
    var before = 0
    for (day in days) {
        val i = day.photos.indexOfFirst { it.uri == uri }
        if (i >= 0) return before + 1 + i
        before += 1 + day.photos.size
    }
    return -1
}

/** How the viewer grows out of a photo's tile and shrinks back into it. */
internal data class TileZoom(val scale: Float, val origin: TransformOrigin) {
    val fromTile: Boolean get() = this != Centre

    companion object {
        /** For a photo whose tile is not on screen. */
        val Centre = TileZoom(0.9f, TransformOrigin.Center)
    }
}

/** The [TileZoom] that puts a photo filling the grid's width exactly on its tile. */
internal fun LazyGridState.zoomTo(uri: Uri?, startPaddingPx: Float): TileZoom {
    val info = layoutInfo
    val tile = info.visibleItemsInfo.firstOrNull { it.key == uri?.toString() } ?: return TileZoom.Centre
    val width = info.viewportSize.width.toFloat()
    val height = info.viewportSize.height.toFloat()
    val scale = tile.size.width / width
    if (width <= 0f || height <= 0f || scale >= 1f) return TileZoom.Centre
    val centre = Offset(
        startPaddingPx + tile.offset.x + tile.size.width / 2f,
        info.beforeContentPadding + tile.offset.y + tile.size.height / 2f,
    )
    // The fixed point of a scaling that moves the screen's centre to the tile's centre.
    fun pivot(screen: Float, tileCentre: Float) = (tileCentre - scale * screen / 2f) / (1f - scale) / screen
    return TileZoom(scale, TransformOrigin(pivot(width, centre.x), pivot(height, centre.y)))
}
