package com.poseit.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.PoseTemplate

/**
 * A pose in a grid or carousel: its picture, 3:4, and its name. Set the width with [modifier].
 *
 * @param aspect width over height of the picture: the pose's own for one that is wider than tall
 * @param onFavorite shows the heart on the picture; null leaves it out
 */
@Composable
fun PoseCard(
    pose: PoseTemplate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    aspect: Float = 3f / 4f,
    favorite: Boolean = false,
    onFavorite: (() -> Unit)? = null,
) {
    Box(modifier) {
        Column(Modifier.clip(MaterialTheme.shapes.large).clickable(onClick = onClick)) {
            PoseImage(pose, Modifier.fillMaxWidth().aspectRatio(aspect), shape = MaterialTheme.shapes.large, label = null)
            Text(
                pose.name,
                Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // At the start, where the floating camera button never covers it.
        if (onFavorite != null) FavoriteButton(pose.name, favorite, onFavorite, Modifier.align(Alignment.TopStart))
    }
}

/** The heart, readable on any picture. It takes up the 48dp it can be tapped in, 4dp more on each side than it shows. */
@Composable
fun FavoriteButton(poseName: String, favorite: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalIconToggleButton(
        checked = favorite,
        onCheckedChange = { onToggle() },
        shapes = IconButtonDefaults.toggleableShapes(),
        modifier = modifier,
        colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            checkedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            checkedContentColor = MaterialTheme.colorScheme.primary,
        ),
    ) {
        Sym(
            if (favorite) PoseitIcons.FavoriteFill else PoseitIcons.Favorite,
            if (favorite) "Remove $poseName from favourites" else "Add $poseName to favourites",
            Modifier.size(20.dp),
        )
    }
}
