package com.poseit.app.ui.camera

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.poseit.app.camera.DeviceTilt
import com.poseit.app.data.GridType
import com.poseit.app.data.GuideStyle
import com.poseit.app.data.guidePhoto
import com.poseit.app.pose.BodyPart
import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.match.CoachHint
import com.poseit.app.pose.match.HintKind
import com.poseit.app.pose.match.MatchResult
import com.poseit.app.pose.scene.OverlayTransform
import com.poseit.app.ui.components.FigurePaint
import com.poseit.app.ui.components.FigureStyle
import com.poseit.app.ui.components.drawPoseFigure
import com.poseit.app.ui.components.fitFrameRect
import com.poseit.app.ui.theme.PoseitTheme
import kotlin.math.abs
import kotlin.math.roundToInt

private const val PICTURE_ALPHA = 0.45f
private const val BACKGROUND_ALPHA = 0.4f

/** Below this a limb is plainly wrong, whatever the hint is about. */
private const val CLEARLY_WRONG = 0.3f

private val ARMS_AND_LEGS = mapOf(
    BodyPart.LEFT_ARM to listOf(Joint.LEFT_SHOULDER, Joint.LEFT_ELBOW, Joint.LEFT_WRIST),
    BodyPart.RIGHT_ARM to listOf(Joint.RIGHT_SHOULDER, Joint.RIGHT_ELBOW, Joint.RIGHT_WRIST),
    BodyPart.LEFT_LEG to listOf(Joint.LEFT_HIP, Joint.LEFT_KNEE, Joint.LEFT_ANKLE),
    BodyPart.RIGHT_LEG to listOf(Joint.RIGHT_HIP, Joint.RIGHT_KNEE, Joint.RIGHT_ANKLE),
)

/** An arm or leg of one of the people in view. */
internal data class WrongLimb(val person: Int, val part: BodyPart)

/** The one limb to point at: what the hint is about, else one that is plainly wrong. Null while the hint is about something else. */
internal fun wrongLimb(match: MatchResult, hint: CoachHint?): WrongLimb? {
    if (hint != null && hint.kind != HintKind.POSE) return null
    val part = hint?.part
    if (hint != null && part != null) {
        val person = match.figures.getOrNull(hint.figureIndex ?: 0)?.detectedIndex ?: return null
        return if (part in ARMS_AND_LEGS) WrongLimb(person, part) else null
    }
    var worst: WrongLimb? = null
    var worstScore = CLEARLY_WRONG
    for (figure in match.figures) {
        val person = figure.detectedIndex ?: continue
        for ((limb, score) in figure.partScores) {
            if (limb in ARMS_AND_LEGS && score < worstScore) {
                worst = WrongLimb(person, limb)
                worstScore = score
            }
        }
    }
    return worst
}

/**
 * What is drawn over the camera picture: the guide to stand in, the limb to correct, and very lightly the grid and the
 * level. It also takes the touches: a tap focuses, one or two fingers move the guide; without a guide a pinch zooms.
 *
 * Positions change with every camera frame. They are read while drawing, so a frame costs one redraw and no
 * recomposition.
 */
@Composable
internal fun GuideOverlay(state: CameraScreenState, frames: CameraFrames, actions: CameraActions, modifier: Modifier = Modifier) {
    val ui = state.ui
    val mirrored = state.mirrored
    val guide = state.settings.guide
    val movable = ui.hasPose && guide != GuideStyle.OFF
    val hint = state.coaching.hint
    val currentActions by rememberUpdatedState(actions)
    val success = PoseitTheme.extra.success
    val wrong = MaterialTheme.colorScheme.primary
    val edge = MaterialTheme.colorScheme.onSurface
    val green = animateFloatAsState(if (state.matched) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "guide colour")
    val limb = remember { Path() }

    var focusedAt by remember { mutableStateOf<Offset?>(null) }
    val focusRing = remember { Animatable(0f) }
    LaunchedEffect(focusedAt) {
        if (focusedAt == null) return@LaunchedEffect
        focusRing.snapTo(1f)
        focusRing.animateTo(0f, tween(durationMillis = 400, delayMillis = 700))
    }

    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTapGestures {
                    focusedAt = it
                    currentActions.focus(it)
                }
            }
            .pointerInput(movable, mirrored) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    if (movable) {
                        currentActions.moveGuide {
                            OverlayMath.applyGesture(it, pan.x, pan.y, zoom, rotation, size.width.toFloat(), size.height.toFloat(), mirrored)
                        }
                    } else if (zoom != 1f) {
                        currentActions.pinchZoom(zoom)
                    }
                }
            }
            .semantics {
                contentDescription = if (movable) {
                    "Camera picture with the outline of the pose. Drag, pinch or twist to move the outline, tap to focus."
                } else {
                    "Camera picture. Tap to focus, pinch to zoom."
                }
            },
    ) {
        ui.sceneLock?.let { drawBackground(it, mirrored) }
        drawGrid(state.settings.grid)
        val pose = ui.pose
        if (pose != null && movable) {
            val image = if (guide == GuideStyle.PICTURE) ui.guidePicture else ui.guideOutline
            drawGuide(pose, image, guide, frames.transform.value, lerp(Color.White, success, green.value), ui.poseMirrored, mirrored)
        }
        if (pose != null && !state.matched) {
            val frame = frames.live.value
            if (frame.aspect == ui.aspect) {
                wrongLimb(frame.match, hint)?.let { w ->
                    frame.displayPeople.getOrNull(w.person)?.let { drawLimb(limb, it, w.part, wrong, edge, mirrored) }
                }
            }
        }
        frames.tilt.value?.let { drawLevel(it) }
        focusedAt?.let { if (focusRing.value > 0f) drawFocusRing(it, focusRing.value) }
    }
}

/** Whether a bitmap for this guide exists or is still on its way; if not, the pose's figure is drawn instead. */
private fun PoseTemplate.hasGuideImage(guide: GuideStyle): Boolean =
    source == PoseSource.BUILT_IN || (if (guide == GuideStyle.PICTURE) guidePhoto else outlineImage) != null

/**
 * The guide lies in the frame the pose was made for, fitted into the preview, then turned, scaled and moved by
 * [transform], the same way the matcher places its joints.
 */
private fun DrawScope.drawGuide(
    pose: PoseTemplate,
    image: ImageBitmap?,
    guide: GuideStyle,
    transform: OverlayTransform,
    line: Color,
    poseMirrored: Boolean,
    mirrored: Boolean,
) {
    if (image == null && pose.hasGuideImage(guide)) return
    val frame = fitFrameRect(size, pose.frameAspect)
    val middle = frame.center
    withTransform({
        if (mirrored) scale(-1f, 1f, center)
        translate(transform.offsetX * size.width, transform.offsetY * size.height)
        rotate(transform.rotation, middle)
        scale(transform.scale, transform.scale, middle)
        if (poseMirrored) scale(-1f, 1f, middle)
    }) {
        if (image != null) {
            val outline = guide == GuideStyle.OUTLINE
            drawImage(
                image,
                dstOffset = IntOffset(frame.left.roundToInt(), frame.top.roundToInt()),
                dstSize = IntSize(frame.width.roundToInt(), frame.height.roundToInt()),
                alpha = if (outline) 1f else PICTURE_ALPHA,
                // Colours the white line and leaves its dark halo dark.
                colorFilter = if (outline && line != Color.White) ColorFilter.tint(line, BlendMode.Modulate) else null,
                filterQuality = FilterQuality.Low,
            )
        } else {
            val halo = FigurePaint(FigureStyle.OUTLINE, Color.Black, partColors = emptyMap(), alpha = 0.4f, strokeWidthPx = 5.dp.toPx(), showFaceMarker = false)
            pose.figures.forEach { drawPoseFigure(it, pose.frameAspect, frame, halo) }
            val white = halo.copy(fill = line, alpha = 1f, strokeWidthPx = 3.dp.toPx())
            pose.figures.forEach { drawPoseFigure(it, pose.frameAspect, frame, white) }
        }
    }
}

private fun DrawScope.drawLimb(path: Path, person: Skeleton, part: BodyPart, color: Color, edge: Color, mirrored: Boolean) {
    path.rewind()
    var joints = 0
    for (joint in ARMS_AND_LEGS.getValue(part)) {
        val p = person[joint] ?: continue
        val x = (if (mirrored) 1f - p.x else p.x) * size.width
        val y = p.y * size.height
        if (joints++ == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (joints < 2) return
    val width = (size.width * 0.05f).coerceAtLeast(14.dp.toPx())
    drawPath(path, edge, alpha = 0.55f, style = Stroke(width + 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, color, alpha = 0.85f, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The picture to line the background up with, cropped to the preview like the camera picture itself. */
private fun DrawScope.drawBackground(image: ImageBitmap, mirrored: Boolean) {
    val shown = size.width / size.height
    val wide = image.width.toFloat() / image.height > shown
    val w = if (wide) (image.height * shown).roundToInt() else image.width
    val h = if (wide) image.height else (image.width / shown).roundToInt()
    if (w <= 0 || h <= 0) return
    withTransform({ if (mirrored) scale(-1f, 1f, center) }) {
        drawImage(
            image,
            srcOffset = IntOffset((image.width - w) / 2, (image.height - h) / 2),
            srcSize = IntSize(w, h),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            alpha = BACKGROUND_ALPHA,
            filterQuality = FilterQuality.Low,
        )
    }
}

private fun DrawScope.drawGrid(type: GridType) {
    val lines = when (type) {
        GridType.NONE -> return
        GridType.THIRDS -> THIRDS
        GridType.GOLDEN -> GOLDEN
        GridType.CENTER -> CENTRE
    }
    val w = 1.dp.toPx()
    for (f in lines) {
        drawLine(Color.White, Offset(size.width * f, 0f), Offset(size.width * f, size.height), w, alpha = GRID_ALPHA)
        drawLine(Color.White, Offset(0f, size.height * f), Offset(size.width, size.height * f), w, alpha = GRID_ALPHA)
    }
}

private const val GRID_ALPHA = 0.22f
private val THIRDS = floatArrayOf(1f / 3f, 2f / 3f)
private val GOLDEN = floatArrayOf(0.382f, 0.618f)
private val CENTRE = floatArrayOf(0.5f)

/** Where level would be and where the phone is; gone as soon as the phone is straight, or lies flat. */
private fun DrawScope.drawLevel(tilt: DeviceTilt) {
    val roll = tilt.rollDegrees
    if (!roll.isFinite() || abs(roll) !in 1.5f..30f || abs(tilt.pitchDegrees) > 60f) return
    val half = 44.dp.toPx()
    val gap = 10.dp.toPx()
    val tick = 16.dp.toPx()
    val w = 2.dp.toPx()
    for (side in intArrayOf(-1, 1)) {
        drawLine(Color.White, center.x + side * (half + gap), center.x + side * (half + gap + tick), w, 0.6f)
    }
    rotate(-roll) { drawLine(Color.White, center.x - half, center.x + half, w, 0.9f) }
}

/** A level line through the middle with a faint dark edge. */
private fun DrawScope.drawLine(color: Color, fromX: Float, toX: Float, width: Float, alpha: Float) {
    val a = Offset(fromX, center.y)
    val b = Offset(toX, center.y)
    drawLine(Color.Black, a, b, width * 2f, StrokeCap.Round, alpha = alpha * 0.3f)
    drawLine(color, a, b, width, StrokeCap.Round, alpha = alpha)
}

private fun DrawScope.drawFocusRing(at: Offset, strength: Float) {
    val r = 30.dp.toPx()
    drawCircle(Color.Black, r, at, alpha = 0.3f * strength, style = Stroke(4.dp.toPx()))
    drawCircle(Color.White, r, at, alpha = strength, style = Stroke(2.dp.toPx()))
}
