package com.poseit.app.ui.camera

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        BoxWithConstraints {
            // The steps come first, two lines each; the picture gets the height they leave, and leaves room for the name.
            val steps = with(LocalDensity.current) { (StepHeight * pose.tips.size).toDp() } + 40.dp
            val pictureHeight = (maxHeight - steps).coerceAtLeast(200.dp).coerceAtMost((maxWidth - NameWidth) * 4f / 3f)
            Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    PoseImage(
                        pose,
                        Modifier.height(pictureHeight).aspectRatio(3f / 4f),
                        shape = MaterialTheme.shapes.large,
                        mirrored = mirrored,
                    )
                    Column(Modifier.weight(1f).height(pictureHeight)) {
                        IconButton(onClose, shapes = IconButtonDefaults.shapes(), modifier = Modifier.align(Alignment.End)) {
                            Sym(PoseitIcons.Close, "Make the picture small again")
                        }
                        Spacer(Modifier.weight(1f))
                        Text(pose.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                        FilledTonalButton(
                            onFlip,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp),
                            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                        ) {
                            Sym(PoseitIcons.Flip, null, Modifier.size(ButtonDefaults.IconSize))
                            Text("Flip", Modifier.padding(start = ButtonDefaults.IconSpacing))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                pose.tips.forEachIndexed { i, tip -> Step(i + 1, tip) }
            }
        }
    }
}

/** Room beside the picture for the name of the pose, and the card's edges. */
private val NameWidth = 156.dp
private val StepHeight = 58.sp

@Composable
private fun Step(number: Int, text: String) {
    Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("$number", Modifier.widthIn(min = 14.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
