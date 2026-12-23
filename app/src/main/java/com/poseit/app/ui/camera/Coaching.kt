package com.poseit.app.ui.camera

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.poseit.app.pose.match.HintKind
import com.poseit.app.ui.components.EmptyState
import com.poseit.app.ui.components.MainButton
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.PoseitTheme
import java.util.Locale
import kotlin.math.abs

/** What the pill says. */
internal data class Cue(val text: String, val tone: CueTone, @DrawableRes val icon: Int? = null)

internal enum class CueTone {
    /** The one correction to make now: read from across the room. */
    CORRECTION,

    /** As large as a correction, but there is nobody in view it could stand in front of. */
    NOBODY,

    /** The pose is right. */
    MATCHED,

    /** Good to know, for whoever stands at the phone. */
    ADVICE,

    /** The pose can't be followed, so the photo doesn't take itself: a button sets the timer. */
    TIMER,

    /** Photos can't be saved until this is allowed. */
    STORAGE,
}

/** Long enough to walk into the picture and copy it. */
private val SUGGESTED_TIMER = TimerOption.Delay(10)

/** One thing at a time, the most useful first. */
internal fun cueFor(state: CameraScreenState): Cue? {
    val hint = state.coaching.hint.takeIf { state.ui.hasPose }
    val untracked = state.ui.detectorError != null && state.ui.hasPose
    return when {
        state.storageBlocked -> Cue("Allow storage access to save photos", CueTone.STORAGE)
        state.matched -> Cue("Hold still", CueTone.MATCHED, PoseitIcons.Check)
        // Right for whoever is alone with the phone on a shelf, and clear enough to someone holding it.
        hint?.kind == HintKind.NO_PERSON && state.ui.audienceMode != AudienceMode.PHOTOGRAPHER ->
            Cue("Step into the picture", CueTone.NOBODY, PoseitIcons.DirectionsWalk)
        hint?.kind == HintKind.NO_PERSON -> Cue(hint.text, CueTone.NOBODY)
        hint != null -> Cue(hint.text, CueTone.CORRECTION, directionIcon(hint.text))
        untracked && state.ui.timer == TimerOption.Off -> Cue("Copy the picture, then use the timer", CueTone.TIMER)
        else -> state.coaching.lighting?.let { Cue(it.text, CueTone.ADVICE, PoseitIcons.Lightbulb) }
    }
}

private val UP = Regex("\\b(raise|lift)\\b", RegexOption.IGNORE_CASE)
private val DOWN = Regex("\\b(lower|drop)\\b", RegexOption.IGNORE_CASE)

/** Up and down read faster as an arrow. Left and right don't: whose left would the arrow mean? */
@DrawableRes
internal fun directionIcon(text: String): Int? = when {
    UP.containsMatchIn(text) -> PoseitIcons.ArrowUpward
    DOWN.containsMatchIn(text) -> PoseitIcons.ArrowDownward
    else -> null
}

@Composable
internal fun CuePill(cue: Cue?, actions: CameraActions, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = cue,
        modifier = modifier,
        contentAlignment = Alignment.BottomCenter,
        transitionSpec = { fadeIn(tween(180, delayMillis = 60)) togetherWith fadeOut(tween(120)) using null },
        label = "cue",
    ) { c ->
        if (c == null) return@AnimatedContent
        val matched = c.tone == CueTone.MATCHED
        Surface(
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            shape = MaterialTheme.shapes.extraLarge,
            color = if (matched) PoseitTheme.extra.success else MaterialTheme.colorScheme.inverseSurface,
            contentColor = if (matched) PoseitTheme.extra.onSuccess else MaterialTheme.colorScheme.inverseOnSurface,
        ) {
            when (c.tone) {
                CueTone.CORRECTION, CueTone.NOBODY, CueTone.MATCHED -> BigCue(c)
                CueTone.ADVICE -> SmallCue(c)
                CueTone.TIMER -> ActionCue(c.text, "Set timer") { actions.setTimer(SUGGESTED_TIMER) }
                CueTone.STORAGE -> ActionCue(c.text, "Allow", actions.allowStorage)
            }
        }
    }
}

@Composable
private fun ActionCue(text: String, action: String, onAction: () -> Unit) {
    Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f, fill = false).padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading))
        TextButton(
            onAction,
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary),
        ) { Text(action, style = MaterialTheme.typography.titleMedium) }
    }
}

/** As large as two lines allow. The size is in dp on purpose: it is a sign to read from afar, not text to read. */
@Composable
private fun BigCue(cue: Cue) {
    val largest = with(LocalDensity.current) { 34.dp.toSp() }
    Row(
        Modifier.heightIn(min = 60.dp).padding(horizontal = 22.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cue.icon?.let { Sym(it, null, Modifier.size(36.dp)) }
        Text(
            cue.text,
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.headlineLarge.copy(lineHeight = 1.08.em, letterSpacing = 0.sp, lineBreak = LineBreak.Heading),
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = largest, stepSize = 1.sp),
            textAlign = if (cue.icon == null) TextAlign.Center else TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SmallCue(cue: Cue) {
    Row(
        Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cue.icon?.let { Sym(it, null) }
        Text(cue.text, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading))
    }
}

/** 3, 2, 1: readable from across the room, small enough to leave the person in view. The dark edge is for white walls. */
@Composable
internal fun CountdownNumber(seconds: Int?, modifier: Modifier = Modifier) {
    val growth = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    AnimatedContent(
        targetState = seconds,
        modifier = modifier,
        contentAlignment = Alignment.Center,
        transitionSpec = { (scaleIn(growth, initialScale = 0.7f) + fadeIn(tween(80))) togetherWith fadeOut(tween(80)) using null },
        label = "countdown",
    ) { s ->
        if (s == null) return@AnimatedContent
        val density = LocalDensity.current
        val style = MaterialTheme.typography.displayLarge.copy(
            fontSize = with(density) { 120.dp.toSp() },
            lineHeight = 1.em,
            letterSpacing = 0.sp,
        )
        Box {
            Text(
                "$s",
                Modifier.clearAndSetSemantics {},
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f),
                style = style.copy(drawStyle = Stroke(with(density) { 7.dp.toPx() }, join = StrokeJoin.Round)),
            )
            Text("$s", Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, color = MaterialTheme.colorScheme.onSurface, style = style)
        }
    }
}

@Composable
internal fun ShotCount(session: SessionInfo) {
    val text = if (session.total == 0) "Photo ${session.shot}" else "Photo ${session.shot} of ${session.total}"
    Surface(shape = MaterialTheme.shapes.extraLarge, color = overPreview(), contentColor = MaterialTheme.colorScheme.onSurface) {
        Text(text, Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.labelLarge)
    }
}

/** The container of small controls on the preview: dark enough for any scene behind it. */
@Composable
private fun overPreview() = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)

@Composable
internal fun FitToMeButton(onClick: () -> Unit) {
    FilledTonalButton(onClick, shapes = ButtonDefaults.shapes(), contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
        Sym(PoseitIcons.AccessibilityNew, null, Modifier.size(ButtonDefaults.IconSize))
        Text("Fit to me", Modifier.padding(start = ButtonDefaults.IconSpacing))
    }
}

private val ZOOM_STEPS = listOf(1f, 2f, 0.5f)

internal fun zoomSteps(range: ClosedFloatingPointRange<Float>): List<Float> = ZOOM_STEPS.filter { it in range }

/** 1x, 2x, 0.5x and round again; from anywhere in between back to 1x. */
internal fun nextZoom(zoom: Float, range: ClosedFloatingPointRange<Float>): Float {
    val steps = zoomSteps(range)
    val at = steps.indexOfFirst { abs(it - zoom) < 0.05f }
    return if (at < 0) 1f else steps[(at + 1) % steps.size]
}

internal fun zoomLabel(zoom: Float): String =
    if (abs(zoom - Math.round(zoom)) < 0.05f) "${Math.round(zoom)}x" else String.format(Locale.UK, "%.1fx", zoom)

/** The zoom now; a tap goes to the next step. Left out on a camera that can't zoom. */
@Composable
internal fun ZoomChip(zoom: Float, range: ClosedFloatingPointRange<Float>, onZoom: (Float) -> Unit) {
    if (zoomSteps(range).size < 2) return
    val label = zoomLabel(zoom)
    FilledIconButton(
        onClick = { onZoom(nextZoom(zoom, range)) },
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier.size(48.dp).semantics { contentDescription = "Zoom $label" },
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = overPreview(), contentColor = MaterialTheme.colorScheme.onSurface),
    ) { Text(label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
}

/** Shown once: what to do with the phone and with yourself. */
@Composable
internal fun TipCard(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("How it works", Modifier.padding(horizontal = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            TipLine(PoseitIcons.Mobile, "Prop the phone up or hand it over")
            TipLine(PoseitIcons.DirectionsWalk, "Step back until the outline fits")
            TipLine(PoseitIcons.PhotoCamera, "Copy the picture. The photo takes itself.")
            MainButton("Got it", onDismiss, Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun TipLine(@DrawableRes icon: Int, text: String) {
    Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Sym(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading))
    }
}

/** In place of the preview when the camera doesn't start or was taken away. */
@Composable
internal fun CameraProblem(message: String, onRetry: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Box(contentAlignment = Alignment.Center) {
            EmptyState(
                PoseitIcons.NoPhotography,
                "The camera isn't working",
                message,
                Modifier.verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Button(onRetry, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 56.dp)) {
                    Text("Try again", Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
