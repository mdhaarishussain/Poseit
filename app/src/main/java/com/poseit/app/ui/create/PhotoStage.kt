package com.poseit.app.ui.create

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.BodyProportions
import com.poseit.app.pose.Skeleton
import com.poseit.app.ui.components.FigurePaint
import com.poseit.app.ui.components.FigureStyle
import com.poseit.app.ui.components.Loading
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.components.drawPoseFigure
import com.poseit.app.ui.editor.SkeletonEditing
import com.poseit.app.pose.Box as Bounds

/**
 * The chosen photo, in the same place through the whole flow: dimmed with a loading sign while the pose is looked for,
 * then everything but the people it found stays dim. In a group, a tap on someone leaves them out or takes them back.
 */
@Composable
internal fun PhotoStage(state: CreateUiState, size: DpSize, onTogglePerson: (Int) -> Unit, modifier: Modifier = Modifier) {
    val photo = state.photo
    val busy = state.step == CreateStep.OPENING || state.step == CreateStep.FINDING
    val review = state.step == CreateStep.REVIEW
    val scrim = MaterialTheme.colorScheme.scrim
    val shade by animateFloatAsState(
        when {
            photo == null -> 0f
            review -> 0.55f
            else -> 0.35f
        },
        MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    val toggle by rememberUpdatedState(onTogglePerson)
    Box(
        modifier
            .size(size)
            .clip(if (size.height < 160.dp) MaterialTheme.shapes.medium else MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .pointerInput(state.people) {
                if (state.people.size < 2) return@pointerInput
                detectTapGestures { tap -> personAt(state.people, tap.x / this.size.width, tap.y / this.size.height)?.let(toggle) }
            },
    ) {
        if (photo != null) Picture(photo, if (review) "Your photo, with everyone found in it standing out" else "Your photo")
        Box(Modifier.fillMaxSize().drawBehind { drawRect(scrim, alpha = shade) })
        if (review) {
            Crossfade(state.cutout, animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()) { cutout ->
                if (cutout != null) Picture(cutout, null) else FoundFigures(state)
            }
            if (state.people.size > 1) {
                state.people.forEachIndexed { i, person ->
                    PersonToggle(i, i in state.selected, { onTogglePerson(i) }, Modifier.aboveHead(person.skeleton, state.imageAspect, size))
                }
            }
        }
        if (busy) {
            Surface(Modifier.align(Alignment.Center), shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                Loading(Modifier.padding(12.dp))
            }
        }
    }
}

@Composable
private fun Picture(bitmap: Bitmap, label: String?) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    Image(image, label, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
}

/** Stands in for the cut-out when only the joints are known: a white outline of each selected person's body. */
@Composable
private fun FoundFigures(state: CreateUiState) {
    val figures = remember(state.people, state.selected) {
        state.selectedPeople.map { person ->
            val seen = person.skeleton.visibleJoints()
            person.skeleton.copy(points = person.skeleton.points.filterKeys { it in seen }, visibility = emptyMap())
        }
    }
    val paint = FigurePaint(style = FigureStyle.OUTLINE, fill = Color.White, partColors = emptyMap(), showFaceMarker = false)
    Canvas(Modifier.fillMaxSize()) {
        val frame = Rect(Offset.Zero, size)
        for (figure in figures) drawPoseFigure(figure, state.imageAspect, frame, paint)
    }
}

@Composable
private fun PersonToggle(index: Int, selected: Boolean, onToggle: () -> Unit, modifier: Modifier) {
    FilledIconToggleButton(
        checked = selected,
        onCheckedChange = { onToggle() },
        shapes = IconButtonDefaults.toggleableShapes(),
        modifier = modifier.size(TOGGLE),
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) { Sym(if (selected) PoseitIcons.Check else PoseitIcons.Add, "Person ${index + 1} from the left", Modifier.size(20.dp)) }
}

private val TOGGLE = 32.dp

/** Centres a [TOGGLE] just above the head of [person] in a photo drawn at [size], kept inside it. */
private fun Modifier.aboveHead(person: Skeleton, aspect: Float, size: DpSize): Modifier {
    val head = SkeletonEditing.headCenter(person, aspect)
    val radius = person.estimatedUnit(aspect) * BodyProportions.HEAD_RADIUS
    val x = head?.let { it.x / aspect } ?: Bounds.around(person.points.values)?.center?.x ?: 0.5f
    val y = (head?.y ?: Bounds.around(person.points.values)?.top ?: 0f) - radius * 1.5f
    val edge = 8.dp
    return offset(
        x = (size.width * x - TOGGLE / 2).coerceIn(edge, size.width - TOGGLE - edge),
        y = (size.height * y - TOGGLE).coerceIn(edge, size.height - TOGGLE - edge),
    )
}

/** Whom a tap at ([x], [y]), 0..1 of the photo, means: the person whose pixels it hits, else the one it is nearest to. */
internal fun personAt(people: List<PhotoPerson>, x: Float, y: Float): Int? {
    people.indices.firstOrNull { people[it].coverage?.contains(x, y) == true }?.let { return it }
    return people.indices
        .mapNotNull { i -> Bounds.around(people[i].skeleton.points.values)?.let { i to it } }
        .filter { (_, box) -> x in box.left - TAP_MARGIN..box.right + TAP_MARGIN && y in box.top - TAP_MARGIN..box.bottom + TAP_MARGIN }
        .minByOrNull { (_, box) -> box.width * box.height }
        ?.first
}

private const val TAP_MARGIN = 0.03f
