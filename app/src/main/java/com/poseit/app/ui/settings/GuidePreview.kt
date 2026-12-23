package com.poseit.app.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.poseit.app.data.GuideStyle
import com.poseit.app.data.PoseSamples
import com.poseit.app.pose.library.BuiltInPoses
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val EXAMPLE = "stand_power_pose"

/** Any room, in the light theme and the dark one: white lines and people both show on it. */
private val Scene = Color(0xFF6B5B50)

/** What the camera shows with this guide: someone not quite in place yet, and the pose to step into. */
@Composable
internal fun GuidePreview(style: GuideStyle, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val person by produceState<ImageBitmap?>(null) {
        value = BuiltInPoses.byId(EXAMPLE)?.let { PoseSamples.cutout(context, it, minWidth = 180) }?.asImageBitmap()
    }
    Canvas(
        modifier
            .size(72.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(Scene)
            // Its own layer, so the outline can be cut out of a filled silhouette.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        val image = person ?: return@Canvas
        // From the head to the hips: large enough to see the line.
        scale(1.75f, pivot = Offset(size.width / 2, size.height * 0.02f)) {
            if (style == GuideStyle.OUTLINE) outline(image)
            translate(left = 1.5.dp.toPx(), top = 1.dp.toPx()) {
                // The outline is drawn first because cutting it out would cut the person too.
                drawPerson(image, blendMode = if (style == GuideStyle.OUTLINE) BlendMode.DstOver else BlendMode.SrcOver)
            }
            if (style == GuideStyle.PICTURE) drawPerson(image, alpha = 0.55f, offset = Offset(-2.dp.toPx(), 0f))
        }
    }
}

/** A white line round [image]'s silhouette. */
private fun DrawScope.outline(image: ImageBitmap) {
    val width = 1.dp.toPx()
    repeat(OUTLINE_STEPS) { i ->
        val angle = 2 * PI * i / OUTLINE_STEPS
        drawPerson(image, offset = Offset((cos(angle) * width).toFloat(), (sin(angle) * width).toFloat()), tint = Color.White)
    }
    drawPerson(image, blendMode = BlendMode.DstOut)
}

private const val OUTLINE_STEPS = 12

private fun DrawScope.drawPerson(
    image: ImageBitmap,
    offset: Offset = Offset.Zero,
    alpha: Float = 1f,
    tint: Color? = null,
    blendMode: BlendMode = BlendMode.SrcOver,
) = translate(offset.x, offset.y) {
    val width = size.height * image.width / image.height
    drawImage(
        image,
        dstOffset = IntOffset(((size.width - width) / 2).roundToInt(), 0),
        dstSize = IntSize(width.roundToInt(), size.height.roundToInt()),
        alpha = alpha,
        colorFilter = tint?.let { ColorFilter.tint(it) },
        blendMode = blendMode,
    )
}
