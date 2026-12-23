package com.poseit.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.Joint
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.Vec2
import com.poseit.app.pose.toDeg
import kotlin.math.abs
import kotlin.math.atan2

/** Skin, hair and clothes of a drawn person. The people of one pose get different ones, to tell them apart. */
class PersonLook private constructor(val skin: Color, val hair: Color, val shirt: Color, val trousers: Color) {
    companion object {
        private val all = listOf(
            PersonLook(skin = Color(0xFFE8B08F), hair = Color(0xFF3B2620), shirt = Color(0xFFF0694A), trousers = Color(0xFF2B3A5C)),
            PersonLook(skin = Color(0xFF8D5A3C), hair = Color(0xFF1F1A1A), shirt = Color(0xFF2F9C95), trousers = Color(0xFF5B4A3F)),
            PersonLook(skin = Color(0xFFF2C6A6), hair = Color(0xFF8A4B2A), shirt = Color(0xFFE9B23C), trousers = Color(0xFF34543F)),
            PersonLook(skin = Color(0xFFB97A52), hair = Color(0xFF2A1D18), shirt = Color(0xFF8E6BBF), trousers = Color(0xFF3D3D46)),
        )

        fun of(index: Int): PersonLook = all[index % all.size]
    }
}

private val Shoe = Color(0xFF7A5442)

/** The same colour in the shade: what lies further back, and sleeves on a shirt. */
private fun Color.shaded(amount: Float) = Color(red * amount, green * amount, blue * amount, alpha)

private sealed interface Shape {
    val color: Color

    /** A limb: round ends of radius [ra] at [a] and [rb] at [b]. */
    class Limb(val a: Offset, val b: Offset, val ra: Float, val rb: Float, override val color: Color) : Shape
    class Oval(val center: Offset, val radii: Size, val degrees: Float, override val color: Color) : Shape

    /** A patch of cloth whose corners are rounded by [radius], drawn outside the outline. */
    class Cloth(val outline: Path, val radius: Float, override val color: Color) : Shape
}

/**
 * Draws [skeleton] as a person in a T-shirt and trousers: someone to recognise yourself in, not a diagram. Works from any
 * side and with joints missing. Coordinates as in [drawPoseFigure]; [contour] is the thin edge around the whole person,
 * [alpha] applies to the person as one.
 */
fun DrawScope.drawPerson(skeleton: Skeleton, aspect: Float, frame: Rect, look: PersonLook, contour: Color, alpha: Float = 1f) {
    val shapes = personShapes(skeleton, aspect, frame, look)
    if (shapes.isEmpty()) {
        // Not even a shoulder to hang a body on: draw what there is.
        return drawPoseFigure(skeleton, aspect, frame, FigurePaint(outline = contour, alpha = alpha))
    }
    val edge = (skeleton.estimatedUnit(aspect) * frame.height * 0.025f).coerceIn(1.25.dp.toPx(), 2.dp.toPx())
    drawIntoCanvas { canvas ->
        if (alpha < 1f) canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { this.alpha = alpha })
        for (shape in shapes) draw(shape, edge, contour)
        for (shape in shapes) draw(shape, 0f, shape.color)
        if (alpha < 1f) canvas.restore()
    }
}

private fun DrawScope.draw(shape: Shape, grow: Float, color: Color) {
    when (shape) {
        is Shape.Limb -> {
            val ra = shape.ra + grow
            val rb = shape.rb + grow
            drawCircle(color, ra, shape.a)
            drawCircle(color, rb, shape.b)
            val along = shape.b - shape.a
            val length = along.getDistance()
            if (length < 0.5f) return
            val side = Offset(-along.y / length, along.x / length)
            drawPath(polygon(shape.a + side * ra, shape.b + side * rb, shape.b - side * rb, shape.a - side * ra), color)
        }
        is Shape.Oval -> rotate(shape.degrees, shape.center) {
            val radii = Size(shape.radii.width + grow, shape.radii.height + grow)
            drawOval(color, shape.center - Offset(radii.width, radii.height), Size(radii.width * 2, radii.height * 2))
        }
        is Shape.Cloth -> {
            drawPath(shape.outline, color, style = Fill)
            drawPath(shape.outline, color, style = Stroke((shape.radius + grow) * 2, join = StrokeJoin.Round))
        }
    }
}

private fun polygon(vararg points: Offset) = Path().apply {
    points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
    close()
}

/** The person from back to front, in pixels: legs, shirt, neck, head, arms. Empty without any shoulder. */
private fun personShapes(skeleton: Skeleton, aspect: Float, frame: Rect, look: PersonLook): List<Shape> {
    val joints = skeleton.toIsotropic(aspect)
    val unit = skeleton.estimatedUnit(aspect)
    val left = joints[Joint.LEFT_SHOULDER]
    val right = joints[Joint.RIGHT_SHOULDER]
    val neck = middle(left, right) ?: return emptyList()
    val hips = middle(joints[Joint.LEFT_HIP], joints[Joint.RIGHT_HIP]) ?: (neck + Vec2(0f, unit))
    val down = (hips - neck).normalized().takeIf { it.length > 0.5f } ?: Vec2(0f, 1f)
    val across = Vec2(down.y, -down.x)

    /** Half the width of the body: seen from the side the two joints nearly meet, but a chest keeps its depth. */
    fun halfWidth(a: Vec2?, b: Vec2?, least: Float): Vec2 {
        val half = if (a != null && b != null) (a - b) * 0.5f else across * (least * unit)
        val width = half.dot(across)
        return across * (maxOf(abs(width), least * unit) * if (width < 0f) -1f else 1f) + down * half.dot(down)
    }
    val shoulder = halfWidth(left, right, 0.17f)
    val hip = halfWidth(joints[Joint.LEFT_HIP], joints[Joint.RIGHT_HIP], 0.15f).let { if (it.dot(across) * shoulder.dot(across) < 0f) it * -1f else it }

    val shapes = mutableListOf<Shape>()
    fun px(p: Vec2) = Offset(frame.left + p.x * frame.height, frame.top + p.y * frame.height)
    fun size(units: Float) = units * unit * frame.height
    fun limb(a: Vec2?, b: Vec2?, widthA: Float, widthB: Float, color: Color) {
        if (a != null && b != null) shapes += Shape.Limb(px(a), px(b), size(widthA) / 2, size(widthB) / 2, color)
    }
    fun oval(center: Vec2, across: Float, along: Float, degrees: Float, color: Color) {
        shapes += Shape.Oval(px(center), Size(size(across), size(along)), degrees, color)
    }

    fun leg(hipJoint: Joint, kneeJoint: Joint, ankleJoint: Joint, footJoint: Joint, color: Color) {
        val knee = joints[kneeJoint]
        val ankle = joints[ankleJoint]
        limb(ankle, joints[footJoint], 0.15f, 0.11f, Shoe)
        limb(knee, ankle, 0.215f, 0.155f, color)
        limb(joints[hipJoint], knee, 0.31f, 0.22f, color)
    }
    leg(Joint.RIGHT_HIP, Joint.RIGHT_KNEE, Joint.RIGHT_ANKLE, Joint.RIGHT_FOOT, look.trousers.shaded(0.84f))
    leg(Joint.LEFT_HIP, Joint.LEFT_KNEE, Joint.LEFT_ANKLE, Joint.LEFT_FOOT, look.trousers)
    limb(hips + hip * 0.7f, hips - hip * 0.7f, 0.34f, 0.34f, look.trousers)

    fun shirtSide(sign: Float): List<Vec2> {
        val s = shoulder * sign
        val h = hip * sign
        return listOf(
            neck + s.normalized() * (0.11f * unit) - down * (0.055f * unit),
            neck + s + down * (0.02f * unit),
            Vec2.lerp(neck + s, hips + h, 0.62f),
            hips + h + h.normalized() * (0.055f * unit) + down * (0.035f * unit),
        )
    }
    val outline = (shirtSide(1f) + shirtSide(-1f).reversed()).map(::px)
    shapes += Shape.Cloth(polygon(*outline.toTypedArray()), size(0.07f), look.shirt)

    val ears = joints[Joint.LEFT_EAR]?.let { l -> joints[Joint.RIGHT_EAR]?.let { r -> Vec2.mid(l, r) } }
    val nose = joints[Joint.NOSE]
    val head = ears ?: nose ?: (neck - down * (0.37f * unit))
    val up = (head - neck).normalized().takeIf { it.length > 0.5f } ?: (down * -1f)
    val tilt = atan2(up.x, -up.y).toDeg()
    limb(neck + up * (0.035f * unit), head - up * (0.05f * unit), 0.19f, 0.15f, look.skin.shaded(0.88f))
    oval(head + up * (0.03f * unit), 0.225f, 0.25f, tilt, look.hair)
    // Their left shoulder on the left of the picture: we see them from behind, and only their hair.
    val fromBehind = left != null && right != null && left.x < right.x - 0.25f * unit
    if (!fromBehind) {
        val sideways = Vec2(-up.y, up.x)
        val turn = if (nose != null && ears != null) ((nose - ears).dot(sideways) * 0.55f).coerceIn(-0.12f * unit, 0.12f * unit) else 0f
        oval(head - up * (0.035f * unit) + sideways * turn, 0.17f, 0.195f, tilt, look.skin)
    }

    fun arm(present: Boolean, sign: Float, elbowJoint: Joint, wristJoint: Joint, handJoint: Joint) {
        val top = if (present) neck + shoulder * (sign * 0.97f) else null
        val elbow = joints[elbowJoint]
        val wrist = joints[wristJoint]
        limb(wrist, joints[handJoint]?.let { hand -> wrist?.let { Vec2.lerp(it, hand, 0.8f) } }, 0.115f, 0.10f, look.skin)
        limb(elbow, wrist, 0.135f, 0.10f, look.skin)
        limb(top, elbow, 0.17f, 0.135f, look.skin)
        limb(top, elbow?.let { e -> top?.let { Vec2.lerp(it, e, 0.5f) } }, 0.225f, 0.205f, look.shirt.shaded(0.93f))
    }
    arm(right != null, -1f, Joint.RIGHT_ELBOW, Joint.RIGHT_WRIST, Joint.RIGHT_HAND)
    arm(left != null, 1f, Joint.LEFT_ELBOW, Joint.LEFT_WRIST, Joint.LEFT_HAND)
    return shapes
}

private fun middle(a: Vec2?, b: Vec2?): Vec2? = if (a != null && b != null) Vec2.mid(a, b) else a ?: b
