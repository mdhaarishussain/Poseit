package com.poseit.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.poseit.app.data.PoseSamples
import com.poseit.app.pose.PoseTemplate

/**
 * The picture of someone doing [pose] ([PoseSamples]), filling [modifier]'s bounds; the drawn figure when the pose has
 * no picture or it can't be read. Give it a size, usually `fillMaxWidth().aspectRatio(3f / 4f)`.
 *
 * @param mirrored shows the pose the other way round
 * @param label what screen readers say, by default "Person doing Hand on hip"; null inside a control that names the pose
 */
@Composable
fun PoseImage(
    pose: PoseTemplate,
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    mirrored: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    label: String? = if (pose.personCount > 1) "People doing ${pose.name}" else "Person doing ${pose.name}",
) {
    val model = remember(pose.id, pose.source, pose.referenceImage) { PoseSamples.picture(pose) }
    var failed by remember(model) { mutableStateOf(false) }
    Box(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier),
    ) {
        if (model == null || failed) {
            PoseFigure(pose, Modifier.fillMaxSize().padding(8.dp), mirrored)
        } else {
            AsyncImage(
                model = model,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = if (mirrored) -1f else 1f },
                alignment = alignment,
                contentScale = contentScale,
                onError = { failed = true },
            )
        }
    }
}
