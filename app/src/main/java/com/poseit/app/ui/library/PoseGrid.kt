package com.poseit.app.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.ui.components.PoseCard
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens

/** Two on a phone, more on a tablet. */
@Composable
internal fun poseColumns(): Int = (LocalConfiguration.current.screenWidthDp / 200).coerceAtLeast(2)

/** The grid of Poses and Saved. [padding] is the scaffold's; the last row scrolls clear of the camera button. */
@Composable
internal fun PoseGrid(state: LazyGridState, columns: Int, padding: PaddingValues, content: LazyGridScope.() -> Unit) {
    val direction = LocalLayoutDirection.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = state,
        modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction) + Dimens.screen,
            end = padding.calculateEndPadding(direction) + Dimens.screen,
            bottom = padding.calculateBottomPadding() + 96.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutter),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** [poses] as cards with hearts; put them [LibraryFiltering.inRows] first. [onToggleFavorite] null: no hearts. */
internal fun LazyGridScope.poseItems(
    poses: List<PoseTemplate>,
    favorites: Set<String>,
    onOpenPose: (String) -> Unit,
    onToggleFavorite: ((String) -> Unit)?,
) = items(
    poses,
    key = { it.id },
    span = { GridItemSpan(if (it.isWide) 2 else 1) },
    contentType = { if (it.isWide) "wide pose" else "pose" },
) { pose ->
    PoseCard(
        pose = pose,
        onClick = { onOpenPose(pose.id) },
        modifier = Modifier.animateItem(),
        aspect = if (pose.isWide) pose.frameAspect else 3f / 4f,
        favorite = pose.id in favorites,
        onFavorite = onToggleFavorite?.let { { it(pose.id) } },
    )
}

/** Opens the camera. Shrinks to its icon while scrolling down, out of the way of the pictures. */
@Composable
internal fun CameraButton(grid: LazyGridState, onClick: () -> Unit) {
    val expanded by remember(grid) { derivedStateOf { !grid.lastScrolledForward || !grid.canScrollBackward } }
    ExtendedFloatingActionButton(
        text = { Text("Camera") },
        icon = { Sym(PoseitIcons.PhotoCameraFill, if (expanded) null else "Camera") },
        onClick = onClick,
        expanded = expanded,
    )
}

/** Lets an item of a [PoseGrid] reach the edges of the screen. */
internal fun Modifier.bleed(): Modifier = layout { measurable, constraints ->
    val edge = Dimens.screen.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + 2 * edge, maxWidth = constraints.maxWidth + 2 * edge))
    layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(-edge, 0) }
}
