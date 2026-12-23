package com.poseit.app.ui.camera

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.ui.components.PoseImage
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym

/** The picture to copy, always in view in the corner of the preview. */
@Composable
internal fun SmallSample(pose: PoseTemplate, mirrored: Boolean, width: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.width(width).aspectRatio(3f / 4f).semantics { contentDescription = "Picture of ${pose.name}. Show it large with the steps" },
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface),
    ) { PoseImage(pose, Modifier.fillMaxSize(), mirrored = mirrored, label = null) }
}

/** The picture large, with the steps, over the preview. A tap anywhere puts it back in its corner. */
@Composable
internal fun LargeSample(pose: PoseTemplate, mirrored: Boolean, onFlip: () -> Unit, onClose: () -> Unit) {
    Surface(onClick = onClose, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // The steps need about 250dp; the picture gets the rest.
            val pictureHeight = (maxHeight - 250.dp).coerceAtLeast(200.dp).coerceAtMost((maxWidth - SideButtons - 24.dp) * 4f / 3f)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PoseImage(
                        pose,
                        Modifier.height(pictureHeight).aspectRatio(3f / 4f),
                        shape = MaterialTheme.shapes.large,
                        mirrored = mirrored,
                    )
                    Column(Modifier.height(pictureHeight), verticalArrangement = Arrangement.SpaceBetween) {
                        IconButton(onClose, shapes = IconButtonDefaults.shapes()) { Sym(PoseitIcons.Close, "Make the picture small again") }
                        FilledTonalIconButton(onFlip, shapes = IconButtonDefaults.shapes()) { Sym(PoseitIcons.Flip, "Flip the pose") }
                    }
                }
                Text(
                    pose.name,
                    Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                pose.tips.forEachIndexed { i, tip -> Step(i + 1, tip) }
            }
        }
    }
}

/** Width of the column of buttons beside the picture. */
private val SideButtons = 56.dp

@Composable
private fun Step(number: Int, text: String) {
    Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.width(16.dp), contentAlignment = Alignment.TopCenter) {
            Text("$number", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
