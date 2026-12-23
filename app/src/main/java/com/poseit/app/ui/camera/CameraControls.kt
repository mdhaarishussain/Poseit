package com.poseit.app.ui.camera

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.poseit.app.camera.FlashMode
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.coach.CaptureState
import com.poseit.app.ui.components.PoseImage
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.PoseitTheme
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

// ------------------------------------------------------------------ top row

/**
 * @param flash null on a camera without one
 * @param showPoseName while the strip, which has the name otherwise, isn't there or is too small for it
 */
@Composable
internal fun CameraTopRow(
    flash: FlashMode?,
    timer: TimerOption,
    poseName: String,
    showPoseName: Boolean,
    capturing: Boolean,
    onClose: () -> Unit,
    onFlash: () -> Unit,
    onTimer: (TimerOption) -> Unit,
    onPhotoshoot: () -> Unit,
    onPoses: () -> Unit,
    onMore: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().height(TopRowHeight).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClose, shapes = IconButtonDefaults.shapes(), enabled = !capturing) { Sym(PoseitIcons.Close, "Close camera") }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { PoseNameButton(poseName, showPoseName, onPoses) }
        if (flash != null) {
            IconButton(onFlash, shapes = IconButtonDefaults.shapes()) {
                when (flash) {
                    FlashMode.OFF -> Sym(PoseitIcons.FlashOff, "Flash off")
                    FlashMode.AUTO -> Sym(PoseitIcons.FlashAuto, "Automatic flash")
                    FlashMode.ON -> Sym(PoseitIcons.FlashOnFill, "Flash on")
                }
            }
        }
        TimerButton(timer, onTimer, onPhotoshoot)
        IconButton(onMore, shapes = IconButtonDefaults.shapes()) { Sym(PoseitIcons.MoreVert, "More") }
    }
}

@Composable
private fun PoseNameButton(name: String, visible: Boolean, onClick: () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        TextButton(
            onClick,
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            contentPadding = PaddingValues(start = 12.dp, end = 4.dp),
        ) {
            Text(name, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            Sym(PoseitIcons.KeyboardArrowDown, "Choose another pose")
        }
    }
}

@Composable
private fun TimerButton(timer: TimerOption, onTimer: (TimerOption) -> Unit, onPhotoshoot: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        when (timer) {
            TimerOption.Off -> IconButton({ open = true }, shapes = IconButtonDefaults.shapes()) { Sym(PoseitIcons.Timer, "Timer off") }
            else -> {
                val photoshoot = timer is TimerOption.Photoshoot
                val label = if (timer is TimerOption.Delay) "Timer ${timer.seconds} seconds" else "Photoshoot on"
                FilledTonalButton(
                    { open = true },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.semantics { contentDescription = label },
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Sym(if (photoshoot) PoseitIcons.BurstMode else PoseitIcons.Timer, null, Modifier.size(20.dp))
                    Text(timer.shortLabel.orEmpty(), Modifier.padding(start = 6.dp).clearAndSetSemantics {})
                }
            }
        }
        DropdownMenu(open, { open = false }, shape = MaterialTheme.shapes.large) {
            TimerItem("No timer", timer == TimerOption.Off) { open = false; onTimer(TimerOption.Off) }
            TimerOption.DELAYS.forEach { s ->
                TimerItem("$s seconds", timer == TimerOption.Delay(s)) { open = false; onTimer(TimerOption.Delay(s)) }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            TimerItem("Photoshoot", timer is TimerOption.Photoshoot, PoseitIcons.BurstMode) { open = false; onPhotoshoot() }
        }
    }
}

/** A tick marks the choice; [icon] shows where there is none. */
@Composable
private fun TimerItem(text: String, selected: Boolean, @DrawableRes icon: Int? = null, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        onClick = onClick,
        modifier = Modifier.semantics { this.selected = selected },
        leadingIcon = {
            when {
                selected -> Sym(PoseitIcons.Check, null, tint = MaterialTheme.colorScheme.primary)
                icon != null -> Sym(icon, null)
            }
        },
    )
}

// ------------------------------------------------------------------ pose strip

internal val StripNameHeight = 26.sp
internal val StripPicturesHeight = 76.dp
private val StripPictureWidth = 49.dp
private val StripItem = StripPictureWidth + 10.dp
private val StripFade = 40.dp

/**
 * The poses in a row; the one in the middle is the one to copy. Swiping picks whichever stops in the middle, a tap picks
 * directly, "All" at the end opens the picker.
 *
 * @param showName the name of the current pose over the pictures
 * @param width of the strip, to centre its pictures
 */
@Composable
internal fun PoseStrip(
    poses: List<PoseTemplate>,
    current: PoseTemplate?,
    showName: Boolean,
    mirrored: Boolean,
    currentMirrored: Boolean,
    width: Dp,
    onSelect: (PoseTemplate) -> Unit,
    onAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val index = poses.indexOfFirst { it.id == current?.id }
    FollowSelection(list, index)
    PickCentred(list) { poses.getOrNull(it)?.let(onSelect) }
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (showName) Arrangement.SpaceBetween else Arrangement.Center,
    ) {
        if (showName) {
            Text(
                current?.name ?: "No pose",
                Modifier.padding(horizontal = 24.dp),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        Box(Modifier.height(StripPicturesHeight)) {
            LazyRow(
                Modifier.fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(horizontal = (width - StripItem) / 2),
                verticalAlignment = Alignment.CenterVertically,
                flingBehavior = rememberSnapFlingBehavior(list, SnapPosition.Center),
            ) {
                items(poses, key = { it.id }) { pose ->
                    val selected = pose.id == current?.id
                    StripPicture(pose, selected, if (selected) currentMirrored else mirrored) { onSelect(pose) }
                }
            }
            AllPosesButton(onAll, Modifier.align(Alignment.CenterEnd))
        }
    }
}

/** Brings the current pose to the middle: at once when the strip appears, moving after that. */
@Composable
private fun FollowSelection(list: LazyListState, index: Int) {
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(index) {
        if (index < 0) return@LaunchedEffect
        if (placed) list.animateScrollToItem(index) else list.scrollToItem(index)
        placed = true
    }
}

@Composable
private fun PickCentred(list: LazyListState, onPick: (Int) -> Unit) {
    val pick by rememberUpdatedState(onPick)
    var swiped by remember { mutableStateOf(false) }
    LaunchedEffect(list) { list.interactionSource.interactions.collect { if (it is DragInteraction.Start) swiped = true } }
    LaunchedEffect(list) {
        snapshotFlow { list.isScrollInProgress }.collectLatest { moving ->
            if (moving || !swiped) return@collectLatest
            delay(60) // between the finger and the fling the list is still for a moment
            swiped = false
            val info = list.layoutInfo
            val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - middle) }?.let { pick(it.index) }
        }
    }
}

@Composable
private fun StripPicture(pose: PoseTemplate, selected: Boolean, mirrored: Boolean, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(StripItem, StripPicturesHeight)
            .clip(MaterialTheme.shapes.large)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = pose.name }
            .then(if (selected) Modifier.border(2.5.dp, ring, MaterialTheme.shapes.large) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        PoseImage(
            pose,
            Modifier.size(StripPictureWidth, StripPicturesHeight - 10.dp),
            shape = MaterialTheme.shapes.medium,
            mirrored = mirrored,
            label = null,
        )
    }
}

/** Stays at the end of the strip; the pictures fade out before it. */
@Composable
private fun AllPosesButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val behind = MaterialTheme.colorScheme.scrim
    Row(modifier) {
        Spacer(Modifier.size(StripFade, StripPicturesHeight).background(Brush.horizontalGradient(0f to behind.copy(alpha = 0f), 0.75f to behind)))
        Surface(color = behind) {
            Surface(
                onClick = onClick,
                modifier = Modifier.padding(end = 12.dp, top = 5.dp, bottom = 5.dp).size(56.dp, StripPicturesHeight - 10.dp)
                    .semantics { contentDescription = "All poses" },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Sym(PoseitIcons.GridView, null)
                    Text("All", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ shutter row

@Composable
internal fun ShutterRow(
    lastPhoto: Uri?,
    running: Boolean,
    timer: TimerOption,
    capturing: Boolean,
    enabled: Boolean,
    matched: Boolean,
    frames: CameraFrames,
    onPhotos: () -> Unit,
    onShutter: () -> Unit,
    onFlipLens: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(ShutterRowHeight),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LastPhotoButton(lastPhoto, enabled = !capturing, onPhotos)
        Shutter(running, timer, capturing, enabled, matched, frames, onShutter)
        FilledTonalIconButton(onFlipLens, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp), enabled = !capturing) {
            Sym(PoseitIcons.Cameraswitch, "Switch camera")
        }
    }
}

@Composable
private fun LastPhotoButton(photo: Uri?, enabled: Boolean, onClick: () -> Unit) {
    if (photo == null) {
        FilledTonalIconButton(onClick, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp), enabled = enabled) {
            Sym(PoseitIcons.PhotoLibrary, "Your photos")
        }
    } else {
        Surface(
            onClick,
            Modifier.size(56.dp).semantics { contentDescription = "Your photos" },
            enabled = enabled,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) { AsyncImage(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

/**
 * The shutter. The ring round it fills as the pose comes closer and turns green when it matches; then it runs down with
 * the countdown.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Shutter(
    running: Boolean,
    timer: TimerOption,
    capturing: Boolean,
    enabled: Boolean,
    matched: Boolean,
    frames: CameraFrames,
    onClick: () -> Unit,
) {
    val fill = remember { Animatable(0f) }
    LaunchedEffect(frames) {
        snapshotFlow {
            when (val c = frames.capture.value) {
                is CaptureState.Countdown -> 1f - c.progress
                is CaptureState.Holding -> 1f
                else -> (frames.score.value ?: 0) / 100f
            }
        }.collectLatest { fill.animateTo(it, spring(stiffness = RING_STIFFNESS)) }
    }
    val ring by animateColorAsState(if (matched) PoseitTheme.extra.success else MaterialTheme.colorScheme.primary, label = "ring")
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { fill.value },
            modifier = Modifier.size(88.dp).clearAndSetSemantics {},
            color = ring,
            strokeWidth = 5.dp,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            gapSize = 0.dp,
        )
        val label = when {
            running -> if (timer is TimerOption.Photoshoot) "Stop the photoshoot" else "Stop the timer"
            timer == TimerOption.Off -> "Take a photo"
            else -> "Start the timer"
        }
        FilledIconButton(
            onClick = onClick,
            shapes = IconButtonDefaults.shapes(shape = CircleShape, pressedShape = MaterialTheme.shapes.large),
            modifier = Modifier.size(64.dp).semantics {
                contentDescription = label
                if (matched) stateDescription = "The pose matches"
            },
            enabled = enabled && !capturing,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.onSurface,
                contentColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                disabledContentColor = MaterialTheme.colorScheme.surface,
            ),
        ) {
            when {
                capturing -> LoadingIndicator(Modifier.size(40.dp), color = MaterialTheme.colorScheme.surface)
                running -> Sym(PoseitIcons.StopFill, null, Modifier.size(36.dp))
                timer.shortLabel != null -> Text(timer.shortLabel.orEmpty(), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Slow enough to hide the jitter of a score that changes with every frame. */
private const val RING_STIFFNESS = 80f
