package com.poseit.app.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.poseit.app.pose.Joint
import com.poseit.app.pose.Vec2
import com.poseit.app.ui.components.PersonLook
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.components.drawPerson
import com.poseit.app.ui.components.fitFrameRect
import com.poseit.app.ui.theme.Dimens
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_VIEW_ZOOM = 4f

/** How far from a dot a finger may land and still grab it. */
private val REACH = 24.dp

/** How strongly the pose's picture shows behind the figure: enough to compare with, not enough to compete. */
private const val PICTURE_ALPHA = 0.4f

/** Maps isotropic frame units (x * aspect, y; see [SkeletonEditing]) to canvas pixels and back. */
internal class EditorViewport(val frame: Rect) {
    fun toPx(p: Vec2) = Offset(frame.left + p.x * frame.height, frame.top + p.y * frame.height)
    fun toIso(o: Offset) = Vec2((o.x - frame.left) / frame.height, (o.y - frame.top) / frame.height)
}

/** Free space around the photo's frame at rest, in pixels. */
internal class FramePadding(val side: Float, val top: Float, val bottom: Float)

/** Leaves a line of text's height above the frame, for the hint. */
internal fun Density.framePadding() = FramePadding(side = Dimens.screen.toPx(), top = 24.sp.toPx() + 20.dp.toPx(), bottom = 8.dp.toPx())

/** The photo's frame inside a canvas of [size], centred within [padding], then zoomed and moved by the view. */
internal fun editorViewport(size: Size, aspect: Float, padding: FramePadding, zoom: Float = 1f, pan: Offset = Offset.Zero): EditorViewport {
    val inner = Size(max(1f, size.width - 2 * padding.side), max(1f, size.height - padding.top - padding.bottom))
    val base = fitFrameRect(inner, aspect).translate(padding.side, padding.top)
    val center = Offset(size.width / 2f, size.height / 2f)
    return EditorViewport(Rect(center + (base.topLeft - center) * zoom + pan, base.size * zoom))
}

/** What a drag changes, in the person's own left and right. */
internal fun DragTarget.label(): String = when (this) {
    DragTarget.Head -> "Head"
    DragTarget.Lean -> "Upper body"
    DragTarget.Move -> "Whole body"
    is DragTarget.JointTarget -> when (joint) {
        Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER -> "Shoulders"
        Joint.LEFT_HIP, Joint.RIGHT_HIP -> "Hips"
        else -> joint.label.replaceFirstChar { it.uppercase() }
    }
}

/** What people reach for first gets the bigger dots. */
private val DragTarget.isMain: Boolean
    get() = this == DragTarget.Head || this is DragTarget.JointTarget && when (joint) {
        Joint.LEFT_ELBOW, Joint.RIGHT_ELBOW, Joint.LEFT_WRIST, Joint.RIGHT_WRIST,
        Joint.LEFT_KNEE, Joint.RIGHT_KNEE, Joint.LEFT_ANKLE, Joint.RIGHT_ANKLE,
        -> true
        else -> false
    }

/**
 * The photo's frame with the people in it. Dots on the selected person bend and move them; a tap selects someone else;
 * two fingers zoom and move the view for precise work.
 *
 * @param picture shown faintly behind the figures, filling the frame
 * @param hint a line of text above the frame
 */
@Composable
internal fun EditorCanvas(viewModel: PoseEditorViewModel, picture: Painter?, modifier: Modifier = Modifier, hint: @Composable () -> Unit) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val haptics = LocalHapticFeedback.current
    val padding = with(LocalDensity.current) { framePadding() }
    val active = viewModel.activeTarget
    // Kept while the dot shrinks back.
    var lastActive by remember { mutableStateOf<DragTarget?>(null) }
    if (active != null) lastActive = active
    val grown by animateFloatAsState(if (active != null) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec())

    val colors = MaterialTheme.colorScheme
    val corner = 28.dp
    // Light dots with a strong coral edge in both themes: they have to show on skin, shirt and trousers.
    val light = colors.surface.luminance() > 0.5f
    val handles = HandlePaint(
        dot = if (light) colors.surface else colors.onSurface,
        edge = if (light) colors.primary else colors.inversePrimary,
        lean = painterResource(PoseitIcons.SwapHoriz),
        move = painterResource(PoseitIcons.OpenWith),
    )

    Box(modifier.clipToBounds()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = "The person in your pose. Drag a dot to bend an arm or a leg." }
                .pointerInput(viewModel) {
                    val reach = REACH.toPx()
                    fun viewport() = editorViewport(size.toSize(), viewModel.aspect, padding, zoom, pan)
                    fun clampPan(p: Offset, z: Float) = Offset(
                        p.x.coerceIn(-size.width * z / 2f, size.width * z / 2f),
                        p.y.coerceIn(-size.height * z / 2f, size.height * z / 2f),
                    )
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val start = viewport()
                        var editing = viewModel.onGestureStart(start.toIso(down.position), reach / start.frame.height)
                        if (editing) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            down.consume()
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            when {
                                pressed.size >= 2 -> {
                                    // Two fingers move the view; an edit in progress is taken back.
                                    if (editing) {
                                        viewModel.onGestureCancel()
                                        editing = false
                                    }
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    if (centroid.isSpecified) {
                                        val newZoom = (zoom * event.calculateZoom()).coerceIn(1f, MAX_VIEW_ZOOM)
                                        val c = centroid - Offset(size.width / 2f, size.height / 2f)
                                        pan = clampPan(c - (c - pan) * (newZoom / zoom) + event.calculatePan(), newZoom)
                                        zoom = newZoom
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                                editing -> {
                                    val change = pressed.firstOrNull { it.id == down.id } ?: pressed.first()
                                    viewModel.onGestureMove(viewport().toIso(change.position))
                                    change.consume()
                                }
                                zoom > 1f -> {
                                    val change = pressed.first()
                                    pan = clampPan(pan + change.positionChange(), zoom)
                                    change.consume()
                                }
                            }
                        }
                        if (editing) viewModel.onGestureEnd()
                        if (zoom < 1.03f) {
                            zoom = 1f
                            pan = Offset.Zero
                        }
                    }
                },
        ) {
            val viewport = editorViewport(size, viewModel.aspect, padding, zoom, pan)
            val frame = Path().apply { addRoundRect(RoundRect(viewport.frame, CornerRadius(corner.toPx() * zoom))) }
            drawPath(frame, colors.surfaceContainerHigh)
            if (picture != null) {
                clipPath(frame) {
                    translate(viewport.frame.left, viewport.frame.top) { with(picture) { draw(viewport.frame.size, alpha = PICTURE_ALPHA) } }
                }
            }
            drawPeople(viewModel, viewport, contour = handles.dot)
            // What lies outside the photo shows, faintly, only while something is being dragged.
            val outside = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                addPath(frame)
            }
            drawPath(outside, colors.surface, alpha = 1f - 0.25f * grown.coerceIn(0f, 1f))
            drawHandles(viewModel, viewport, REACH.toPx(), handles, lastActive, grown)
        }

        Box(Modifier.aboveFrame { size -> editorViewport(size, viewModel.aspect, padding).frame.top }) { hint() }
        if (active != null) {
            DragLabel(active, Modifier.above { size -> viewModel.handle(active)?.let { editorViewport(size, viewModel.aspect, padding, zoom, pan).toPx(it) } })
        }
        AnimatedVisibility(zoom > 1f, Modifier.align(Alignment.BottomEnd).padding(12.dp), enter = fadeIn(), exit = fadeOut()) {
            FilledTonalIconButton({ zoom = 1f; pan = Offset.Zero }, shapes = IconButtonDefaults.shapes()) {
                Sym(PoseitIcons.ZoomOutMap, "Show the whole photo")
            }
        }
    }
}

private fun PoseEditorViewModel.handle(target: DragTarget): Vec2? =
    figures.getOrNull(selected)?.let { figure -> SkeletonEditing.handles(figure, aspect).firstOrNull { it.target == target }?.position }

@Composable
private fun DragLabel(target: DragTarget, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.inverseSurface) {
        Text(target.label(), Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}

/** Puts this across the parent's width, its lower edge where the frame starts. */
private fun Modifier.aboveFrame(frameTop: (Size) -> Float) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0))
    layout(constraints.maxWidth, constraints.maxHeight) {
        val top = frameTop(Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())) - placeable.height
        placeable.place(0, top.roundToInt().coerceAtLeast(0))
    }
}

/** Centres this above the point [anchor] gives for the parent's size, clear of the finger; below it near the top edge. */
private fun Modifier.above(anchor: (Size) -> Offset?) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(constraints.maxWidth, constraints.maxHeight) {
        val point = anchor(Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())) ?: return@layout
        val gap = 40.dp.toPx()
        val x = (point.x - placeable.width / 2f).coerceIn(0f, max(0f, constraints.maxWidth - placeable.width.toFloat()))
        val y = (point.y - gap - placeable.height).takeIf { it >= 0f } ?: (point.y + gap)
        placeable.place(x.roundToInt(), y.roundToInt())
    }
}

/** Everyone in the pose; with several people, the ones not being changed step back. */
private fun DrawScope.drawPeople(viewModel: PoseEditorViewModel, viewport: EditorViewport, contour: Color) {
    viewModel.figures.forEachIndexed { i, person ->
        drawPerson(person, viewModel.aspect, viewport.frame, PersonLook.of(i), contour, alpha = if (i == viewModel.selected) 1f else 0.45f)
    }
}

private class HandlePaint(val dot: Color, val edge: Color, val lean: Painter, val move: Painter)

/**
 * The dots of the selected person that a finger with [reach] can grab; the one being dragged ([active]) swells and turns
 * coral, by [grown] (0..1).
 */
private fun DrawScope.drawHandles(
    viewModel: PoseEditorViewModel,
    viewport: EditorViewport,
    reach: Float,
    paint: HandlePaint,
    active: DragTarget?,
    grown: Float,
) {
    val person = viewModel.figures.getOrNull(viewModel.selected) ?: return
    val unit = person.estimatedUnit(viewModel.aspect) * viewport.frame.height
    val main = (unit * 0.07f).coerceIn(4.dp.toPx(), 6.5.dp.toPx())
    val edge = 2.dp.toPx()
    val shown = SkeletonEditing.reachableHandles(person, viewModel.aspect, reach / viewport.frame.height)
    // Dragged out of the picture, or grabbed by the arm itself: its dot shows all the same.
    val dragged = if (grown > 0f && shown.none { it.target == active }) SkeletonEditing.handles(person, viewModel.aspect).filter { it.target == active } else emptyList()
    val handles = (shown + dragged).sortedBy { if (it.target == active) 2 else if (it.target.isMain) 1 else 0 }
    for (handle in handles) {
        val center = viewport.toPx(handle.position)
        val swell = if (handle.target == active) grown else 0f
        val icon = when (handle.target) {
            DragTarget.Lean -> paint.lean
            DragTarget.Move -> paint.move
            else -> null
        }
        val rest = main * if (icon != null) 1.5f else if (handle.target.isMain) 1f else 0.7f
        val radius = rest + (14.dp.toPx() - rest).coerceAtLeast(0f) * swell
        if (swell > 0f) drawCircle(paint.edge.copy(alpha = 0.24f * swell.coerceAtMost(1f)), radius * 2f, center)
        val hot = swell > 0.5f
        drawCircle(if (hot) paint.dot else paint.edge, radius + edge, center)
        drawCircle(if (hot) paint.edge else paint.dot, radius, center)
        if (icon != null) {
            val side = radius * 1.5f
            translate(center.x - side / 2f, center.y - side / 2f) {
                with(icon) { draw(Size(side, side), colorFilter = ColorFilter.tint(if (hot) paint.dot else paint.edge)) }
            }
        }
    }
}
