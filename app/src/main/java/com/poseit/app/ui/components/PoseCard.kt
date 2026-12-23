package com.poseit.app.ui.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.PoseTemplate

/**
 * A pose in a grid or carousel: its picture, 3:4, and its name. Set the width with [modifier].
 *
 * @param aspect width over height of the picture: the pose's own for one that is wider than tall
 * @param detail a short second line, only where it helps to choose
 * @param onFavorite shows the heart on the picture; null leaves it out
 */
@Composable
fun PoseCard(
    pose: PoseTemplate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    aspect: Float = 3f / 4f,
    detail: String? = null,
    favorite: Boolean = false,
    onFavorite: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    Box(modifier) {
        Column(
            Modifier
                .clip(MaterialTheme.shapes.large)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    onClick = onClick,
                    onLongClick = onLongClick?.let { { haptics.performHapticFeedback(HapticFeedbackType.LongPress); it() } },
                ),
        ) {
            PoseImage(pose, Modifier.fillMaxWidth().aspectRatio(aspect), shape = MaterialTheme.shapes.large, label = null)
            Text(
                pose.name,
                Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = if (detail == null) 8.dp else 0.dp),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                Text(
                    detail,
                    Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onFavorite != null) FavoriteButton(favorite, onFavorite, Modifier.align(Alignment.TopEnd).padding(4.dp))
    }
}

/** The heart, readable on any picture. */
@Composable
fun FavoriteButton(favorite: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalIconToggleButton(
        checked = favorite,
        onCheckedChange = { onToggle() },
        shapes = IconButtonDefaults.toggleableShapes(),
        modifier = modifier.size(40.dp),
        colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            checkedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            checkedContentColor = MaterialTheme.colorScheme.primary,
        ),
    ) {
        Sym(if (favorite) PoseitIcons.FavoriteFill else PoseitIcons.Favorite, if (favorite) "Remove from saved" else "Save pose", Modifier.size(20.dp))
    }
}
