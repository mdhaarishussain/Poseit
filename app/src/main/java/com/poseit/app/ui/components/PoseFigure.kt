package com.poseit.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.BodyPart
import com.poseit.app.pose.Bone
import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.Vec2
import com.poseit.app.pose.render.FigureShape
import com.poseit.app.pose.render.FigureShapes
import kotlin.math.max

/** A drawn person: skin, a coral top and navy trousers, so it reads as someone and not as a diagram. */
object FigureColors {
    val skin = Color(0xFFE8B08F)
    val top = Color(0xFFDB340D)
    val trousers = Color(0xFF2B3A5C)
    val face = Color(0xFF6B3A24)

    /** The tops of the second, third, ... person of a pose. */
    val tops = listOf(top, Color(0xFF00696C), Color(0xFFB07A00), Color(0xFF7A4B8F), Color(0xFF3B6939), Color(0xFF9C4162))

    fun person(index: Int = 0): Map<BodyPart, Color> = mapOf(
        BodyPart.HEAD to skin, BodyPart.TORSO to tops[index % tops.size],
        BodyPart.LEFT_ARM to skin, BodyPart.RIGHT_ARM to skin,
        BodyPart.LEFT_LEG to trousers, BodyPart.RIGHT_LEG to trousers,
    )
}

enum class FigureStyle { SILHOUETTE, OUTLINE, STICK }

/**
 * How to paint a figure.
 * @param fill body colour (SILHOUETTE) or line colour (OUTLINE, STICK) of the parts not in [partColors]
 * @param outline the contour around a silhouette (Color.Transparent = none)
 * @param partColors colours per body part: [FigureColors.person], or match feedback in the camera
 * @param alpha opacity of the whole figure, applied once, so overlapping limbs don't get darker
 * @param strokeWidthPx contour or line width in pixels (0 = automatic, relative to body size)
 * @param faceColor the dot that shows which way the head faces
 */
data class FigurePaint(
    val style: FigureStyle = FigureStyle.SILHOUETTE,
    val fill: Color = FigureColors.skin,
    val outline: Color = Color.White,
    val partColors: Map<BodyPart, Color> = FigureColors.person(),
    val alpha: Float = 1f,
    val strokeWidthPx: Float = 0f,
    val showFaceMarker: Boolean = true,
    val faceColor: Color = FigureColors.face,
)

/**
 * Draws [skeleton] whose coordinates are normalized to a frame of aspect [aspect] (width/height) that is drawn
 * at [frameRect] (pixels). With [flipX] the figure is mirrored for display (front-camera preview) WITHOUT
 * changing which limbs are coloured as left/right.
 */
fun DrawScope.drawPoseFigure(
    skeleton: Skeleton,
    aspect: Float,
    frameRect: Rect,
    paint: FigurePaint,
    flipX: Boolean = false,
) {
    val shapes = FigureShapes.build(skeleton, aspect)
    if (shapes.isEmpty()) return
    val h = frameRect.height
    fun px(p: Vec2): Offset = if (flipX) Offset(frameRect.right - p.x * h, frameRect.top + p.y * h) else Offset(frameRect.left + p.x * h, frameRect.top + p.y * h)
    val unitPx = skeleton.estimatedUnit(aspect) * h
    // The contour grows with the figure but stays a fine line: at least 1.25dp so a small tile keeps a visible
    // edge, at most 2.25dp so a big figure (onboarding, detail, editor) looks crisp instead of outlined in marker.
    val autoStroke = if (paint.strokeWidthPx > 0f) paint.strokeWidthPx else (unitPx * 0.03f).coerceIn(1.25.dp.toPx(), 2.25.dp.toPx())

    fun colorFor(part: BodyPart): Color = paint.partColors[part] ?: paint.fill

    when (paint.style) {
        FigureStyle.STICK -> drawStick(skeleton, aspect, ::px, unitPx, paint, ::colorFor)
        FigureStyle.SILHOUETTE, FigureStyle.OUTLINE -> {
            drawIntoCanvas { canvas ->
                canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { alpha = paint.alpha.coerceIn(0f, 1f) })
                // 1) contour: every shape inflated by the stroke width. A translucent silhouette contour is drawn
                //    opaque into its own layer and faded as a whole, so overlapping shapes don't darken the joints.
                val contourColor = if (paint.style == FigureStyle.OUTLINE) null else paint.outline
                if (paint.style == FigureStyle.OUTLINE || paint.outline.alpha > 0f) {
                    val fadeContour = contourColor != null && contourColor.alpha < 1f
                    if (fadeContour) canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { alpha = contourColor!!.alpha })
                    val solid = contourColor?.copy(alpha = 1f)
                    for (s in shapes) drawShape(s, ::px, h, inflatePx = autoStroke, color = solid ?: colorFor(s.part))
                    if (fadeContour) canvas.restore()
                }
                // 2) body: fill (silhouette) or punch a hole (outline)
                for (s in shapes) {
                    if (paint.style == FigureStyle.OUTLINE) {
                        drawShape(s, ::px, h, inflatePx = 0f, color = Color.Black, blendMode = BlendMode.Clear)
                    } else {
                        drawShape(s, ::px, h, inflatePx = 0f, color = colorFor(s.part))
                    }
                }
                if (paint.showFaceMarker) {
                    FigureShapes.noseMarker(skeleton, aspect)?.let { n ->
                        val c = if (paint.style == FigureStyle.OUTLINE) colorFor(BodyPart.HEAD) else paint.faceColor
                        val radius = max(2f, n.radius * h)
                        // Keep the dot inside the head: on a profile the nose joint sits on the head's edge, and a
                        // dot drawn there bites a dark notch out of the silhouette. Drawing only; matching is untouched.
                        val head = shapes.lastOrNull { it is FigureShape.Circle && it.part == BodyPart.HEAD } as FigureShape.Circle?
                        var center = px(n.center)
                        if (head != null) {
                            val hc = px(head.center)
                            val limit = (head.radius * h - radius - 1.5.dp.toPx()).coerceAtLeast(0f)
                            val d = center - hc
                            val dist = d.getDistance()
                            if (dist > limit && dist > 0f) center = hc + d * (limit / dist)
                        }
                        drawCircle(c, radius = radius, center = center)
                    }
                }
                canvas.restore()
            }
        }
    }
}

private fun DrawScope.drawShape(
    s: FigureShape,
    px: (Vec2) -> Offset,
    h: Float,
    inflatePx: Float,
    color: Color,
    blendMode: BlendMode = BlendMode.SrcOver,
) {
    when (s) {
        is FigureShape.Circle -> drawCircle(color, radius = s.radius * h + inflatePx, center = px(s.center), blendMode = blendMode)
        is FigureShape.Capsule -> {
            val a = px(s.a)
            val b = px(s.b)
            val ra = s.widthA * h / 2f + inflatePx
            val rb = s.widthB * h / 2f + inflatePx
            drawTaperedCapsule(a, b, ra, rb, color, blendMode)
        }
        is FigureShape.Polygon -> {
            val path = Path()
            s.points.forEachIndexed { i, p ->
                val o = px(p)
                if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
            }
            path.close()
            drawPath(path, color, blendMode = blendMode)
            if (inflatePx > 0f) {
                drawPath(path, color, style = Stroke(width = inflatePx * 2f, join = androidx.compose.ui.graphics.StrokeJoin.Round), blendMode = blendMode)
            }
        }
    }
}

/** A stick with round ends of radius [ra] at [a] and [rb] at [b]. */
private fun DrawScope.drawTaperedCapsule(a: Offset, b: Offset, ra: Float, rb: Float, color: Color, blendMode: BlendMode) {
    drawCircle(color, ra, a, blendMode = blendMode)
    drawCircle(color, rb, b, blendMode = blendMode)
    val d = b - a
    val len = d.getDistance()
    if (len < 0.5f) return
    val nx = -d.y / len
    val ny = d.x / len
    val path = Path().apply {
        moveTo(a.x + nx * ra, a.y + ny * ra)
        lineTo(b.x + nx * rb, b.y + ny * rb)
        lineTo(b.x - nx * rb, b.y - ny * rb)
        lineTo(a.x - nx * ra, a.y - ny * ra)
        close()
    }
    drawPath(path, color, blendMode = blendMode)
}

private fun DrawScope.drawStick(
    skeleton: Skeleton,
    aspect: Float,
    px: (Vec2) -> Offset,
    unitPx: Float,
    paint: FigurePaint,
    colorFor: (BodyPart) -> Color,
) {
    val iso = skeleton.toIsotropic(aspect)
    val w = if (paint.strokeWidthPx > 0f) paint.strokeWidthPx else (unitPx * 0.09f).coerceIn(1.5.dp.toPx(), 3.dp.toPx())
    val alpha = paint.alpha
    for (bone in Bone.entries) {
        val a = iso[bone.from] ?: continue
        val b = iso[bone.to] ?: continue
        drawLine(colorFor(bone.part).copy(alpha = alpha), px(a), px(b), strokeWidth = w, cap = StrokeCap.Round)
    }
    val ms = skeleton.midShoulder()?.let { Vec2(it.x * aspect, it.y) }
    val head = FigureShapes.headCenter(iso, skeleton.estimatedUnit(aspect), ms)
    if (head != null) {
        if (ms != null) drawLine(colorFor(BodyPart.HEAD).copy(alpha = alpha), px(ms), px(head), strokeWidth = w, cap = StrokeCap.Round)
        drawCircle(colorFor(BodyPart.HEAD).copy(alpha = alpha), radius = unitPx * 0.2f, center = px(head), style = Stroke(w))
    }
    for ((j, p) in iso) {
        if (j in Joint.FACE) continue
        val part = when {
            j.isLeft == null -> BodyPart.HEAD
            j.name.contains("SHOULDER") || j.name.contains("HIP") -> BodyPart.TORSO
            j.name.contains("ELBOW") || j.name.contains("WRIST") || j.name.contains("HAND") -> if (j.isLeft == true) BodyPart.LEFT_ARM else BodyPart.RIGHT_ARM
            else -> if (j.isLeft == true) BodyPart.LEFT_LEG else BodyPart.RIGHT_LEG
        }
        drawCircle(colorFor(part).copy(alpha = alpha), radius = w * 0.75f, center = px(p))
    }
}

/** Fits a frame of [aspect] (contain, centred) inside [size]. */
fun fitFrameRect(size: Size, aspect: Float): Rect {
    val viewAspect = size.width / size.height
    return if (viewAspect > aspect) {
        val w = size.height * aspect
        Rect(Offset((size.width - w) / 2f, 0f), Size(w, size.height))
    } else {
        val h = size.width / aspect
        Rect(Offset(0f, (size.height - h) / 2f), Size(size.width, h))
    }
}

/** All the people of [pose], drawn, in the pose's own frame, centred in [modifier]'s bounds. */
@Composable
fun PoseFigure(pose: PoseTemplate, modifier: Modifier = Modifier, mirrored: Boolean = false) {
    val figures = remember(pose, mirrored) { if (mirrored) pose.figures.map { it.mirrored() } else pose.figures }
    val contour = MaterialTheme.colorScheme.surfaceContainerLowest
    Canvas(modifier) {
        val rect = fitFrameRect(size, pose.frameAspect)
        clipRect(rect.left, rect.top, rect.right, rect.bottom) {
            figures.forEachIndexed { i, figure ->
                drawPoseFigure(figure, pose.frameAspect, rect, FigurePaint(outline = contour, partColors = FigureColors.person(i)))
            }
        }
    }
}
