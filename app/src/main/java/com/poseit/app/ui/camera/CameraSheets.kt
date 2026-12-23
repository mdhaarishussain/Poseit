package com.poseit.app.ui.camera

import androidx.annotation.DrawableRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poseit.app.camera.SceneAspect
import com.poseit.app.data.GridType
import com.poseit.app.data.GuideStyle
import com.poseit.app.data.Strictness
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseSource
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.ui.components.PoseImage
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens
import kotlin.math.roundToInt

/** A sheet that opens in full, stops below the status bar and is dragged or tapped away. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = ModalBottomSheet(
    onDismissRequest = onDismiss,
    modifier = Modifier.statusBarsPadding(),
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content = content,
)

// ------------------------------------------------------------------ More

/** Everything of the camera that isn't needed for every photo. */
@Composable
internal fun MoreSheet(state: CameraScreenState, actions: CameraActions, onDismiss: () -> Unit) =
    FullSheet(onDismiss) { MoreOptions(state, actions) }

@Composable
internal fun MoreOptions(state: CameraScreenState, actions: CameraActions) {
    val ui = state.ui
    val settings = state.settings
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
        SheetSection("Taking the photo", first = true)
        SwitchRow(PoseitIcons.MotionPhotosAuto, "Take the photo for me", "As soon as you match the picture", settings.autoCapture) { on ->
            actions.changeSettings { it.copy(autoCapture = on) }
        }
        ChoiceRow(PoseitIcons.CenterFocusStrong, "How closely to match", Strictness.entries, settings.strictness, { it.label }) { choice ->
            actions.changeSettings { it.copy(strictness = choice) }
        }
        SwitchRow(
            PoseitIcons.FrontHand,
            "Raise a hand to start",
            if (ui.templateRaisesHand) "Paused, because this pose has a raised hand" else "Hold a hand above your head to start the timer",
            ui.handRaiseEnabled,
            onChange = actions.setHandRaise,
        )

        SheetSection("Help with the pose")
        SwitchRow(PoseitIcons.VolumeUp, "Spoken help", "Hear what to change", settings.voiceGuidance) { on ->
            actions.changeSettings { it.copy(voiceGuidance = on) }
        }
        MenuRow(PoseitIcons.Hearing, "Who hears the hints", AudienceMode.entries, ui.audienceMode, { it.choice }, actions.setAudience)
        ChoiceRow(PoseitIcons.AccessibilityNew, "Guide on the picture", GuideStyle.entries, settings.guide, { it.short }) { choice ->
            actions.changeSettings { it.copy(guide = choice) }
        }
        SwitchRow(PoseitIcons.Flip, "Flip the pose", "Left and right change sides", ui.poseMirrored, enabled = ui.hasPose) { actions.flipPose() }

        SheetSection("Picture")
        ChoiceRow(PoseitIcons.AspectRatio, "Photo shape", SceneAspect.entries, ui.aspect, { it.label }, actions.setAspect)
        if (state.exposureRange.first < state.exposureRange.last) BrightnessRow(ui.exposureIndex, state.exposureRange, actions.setExposure)
        MenuRow(PoseitIcons.GridOn, "Grid", GridType.entries, settings.grid, { it.label }) { choice ->
            actions.changeSettings { it.copy(grid = choice) }
        }
        SwitchRow(PoseitIcons.Wallpaper, "Match the background", "Keeps a faded copy of this view to line up the next photo", ui.sceneLock != null) {
            actions.matchBackground()
        }
    }
}

private val GuideStyle.short: String
    get() = when (this) {
        GuideStyle.OUTLINE -> "Outline"
        GuideStyle.PICTURE -> "Picture"
        GuideStyle.OFF -> "Off"
    }

private val AudienceMode.choice: String
    get() = when (this) {
        AudienceMode.AUTO -> "Automatic"
        AudienceMode.SUBJECT -> "The person posing"
        AudienceMode.PHOTOGRAPHER -> "The person with the phone"
    }

@Composable
private fun SheetSection(text: String, first: Boolean = false) = Text(
    text,
    Modifier.padding(start = Dimens.screen, end = Dimens.screen, top = if (first) 0.dp else 20.dp, bottom = 4.dp).semantics { heading() },
    style = MaterialTheme.typography.titleLarge,
)

/** List items take the sheet's own colour. */
@Composable
private fun rowColors() = ListItemDefaults.colors(containerColor = Color.Transparent)

@Composable
private fun SwitchRow(
    @DrawableRes icon: Int,
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) = ListItem(
    headlineContent = { Text(title) },
    modifier = Modifier.toggleable(checked, enabled, Role.Switch, onValueChange = onChange),
    supportingContent = { Text(detail) },
    leadingContent = { Sym(icon, null) },
    trailingContent = { Switch(checked, null, enabled = enabled) },
    colors = rowColors(),
)

/** A few short choices, all in view. */
@Composable
private fun <T> ChoiceRow(@DrawableRes icon: Int, title: String, choices: List<T>, chosen: T, label: (T) -> String, onChoose: (T) -> Unit) {
    Column(Modifier.padding(bottom = 8.dp)) {
        ListItem(headlineContent = { Text(title) }, leadingContent = { Sym(icon, null) }, colors = rowColors())
        // Under the title, past the icon.
        Choices(choices, chosen, label, onChoose, Modifier.padding(start = Dimens.screen + 40.dp, end = Dimens.screen))
    }
}

/** Connected buttons of which one is on. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> Choices(
    choices: List<T>,
    chosen: T,
    label: (T) -> String,
    onChoose: (T) -> Unit,
    modifier: Modifier = Modifier,
    weight: (T) -> Float = { 1f },
) {
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        choices.forEachIndexed { i, choice ->
            ToggleButton(
                checked = choice == chosen,
                onCheckedChange = { onChoose(choice) },
                modifier = Modifier.weight(weight(choice)).heightIn(min = 48.dp).semantics { role = Role.RadioButton },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    choices.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.toggleButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) { Text(label(choice), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/** Longer choices: the row says which one is on and opens the others. */
@Composable
private fun <T> MenuRow(@DrawableRes icon: Int, title: String, choices: List<T>, chosen: T, label: (T) -> String, onChoose: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ListItem(
            headlineContent = { Text(title) },
            modifier = Modifier.clickable(role = Role.DropdownList) { open = true },
            supportingContent = { Text(label(chosen)) },
            leadingContent = { Sym(icon, null) },
            trailingContent = { Sym(PoseitIcons.KeyboardArrowDown, null) },
            colors = rowColors(),
        )
        Box(Modifier.align(Alignment.BottomEnd).padding(end = Dimens.screen)) {
            DropdownMenu(open, { open = false }, shape = MaterialTheme.shapes.large) {
                choices.forEach { choice ->
                    DropdownMenuItem(
                        text = { Text(label(choice), style = MaterialTheme.typography.bodyLarge) },
                        onClick = { open = false; onChoose(choice) },
                        modifier = Modifier.semantics { selected = choice == chosen },
                        leadingIcon = { if (choice == chosen) Sym(PoseitIcons.Check, null, tint = MaterialTheme.colorScheme.primary) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BrightnessRow(index: Int, range: IntRange, onChange: (Int) -> Unit) {
    var value by remember(index) { mutableFloatStateOf(index.toFloat()) }
    ListItem(
        headlineContent = { Text("Brightness") },
        leadingContent = { Sym(PoseitIcons.LightMode, null) },
        supportingContent = {
            Slider(
                value = value.coerceIn(range.first.toFloat(), range.last.toFloat()),
                onValueChange = { value = it; onChange(it.roundToInt()) },
                modifier = Modifier.semantics { contentDescription = "Brightness" },
                valueRange = range.first.toFloat()..range.last.toFloat(),
            )
        },
        colors = rowColors(),
    )
}

// ------------------------------------------------------------------ pose picker

/** One chip of the picker: the saved poses or a category. */
private data class PoseGroup(val label: String, val poses: List<PoseTemplate>)

private val PoseTemplate.isOwn: Boolean get() = source != PoseSource.BUILT_IN || category == PoseCategory.CUSTOM

private fun groupsOf(poses: List<PoseTemplate>, favorites: Set<String>): List<PoseGroup> = buildList {
    add(PoseGroup("Saved", poses.filter { it.id in favorites }))
    add(PoseGroup(PoseCategory.CUSTOM.label, poses.filter { it.isOwn }))
    PoseCategory.entries.filter { it != PoseCategory.CUSTOM }.forEach { c -> add(PoseGroup(c.label, poses.filter { it.category == c && !it.isOwn })) }
}.filter { it.poses.isNotEmpty() }

@Composable
internal fun PosePickerSheet(
    poses: List<PoseTemplate>,
    favorites: Set<String>,
    current: PoseTemplate?,
    mirrored: Boolean,
    onSelect: (PoseTemplate?) -> Unit,
    onDismiss: () -> Unit,
) = FullSheet(onDismiss) { PosePicker(poses, favorites, current, mirrored, onSelect) }

@Composable
internal fun ColumnScope.PosePicker(
    poses: List<PoseTemplate>,
    favorites: Set<String>,
    current: PoseTemplate?,
    mirrored: Boolean,
    onSelect: (PoseTemplate?) -> Unit,
) {
    val groups = remember(poses, favorites) { groupsOf(poses, favorites) }
    // The group of the pose in use, so its neighbours are what you see first.
    var chosen by remember { mutableStateOf(groups.lastOrNull { g -> g.poses.any { it.id == current?.id } }?.label) }
    val group = groups.firstOrNull { it.label == chosen } ?: groups.firstOrNull() ?: return
    Row(
        Modifier.fillMaxWidth().padding(start = Dimens.screen, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Choose a pose", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        TextButton({ onSelect(null) }, shapes = ButtonDefaults.shapes()) { Text("No pose") }
    }
    val chips = rememberLazyListState(initialFirstVisibleItemIndex = groups.indexOf(group).coerceAtLeast(0))
    LazyRow(
        Modifier.selectableGroup(),
        state = chips,
        contentPadding = PaddingValues(horizontal = Dimens.screen),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(groups, key = { it.label }) { g -> FilterChip(g == group, { chosen = g.label }, label = { Text(g.label) }) }
    }
    LazyVerticalGrid(
        GridCells.Adaptive(minSize = 100.dp),
        Modifier.weight(1f, fill = false),
        contentPadding = PaddingValues(start = Dimens.screen, end = Dimens.screen, top = 8.dp, bottom = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutter),
        verticalArrangement = Arrangement.spacedBy(Dimens.gutter),
    ) {
        items(group.poses, key = { it.id }) { pose -> PickerTile(pose, pose.id == current?.id, mirrored) { onSelect(pose) } }
    }
}

@Composable
private fun PickerTile(pose: PoseTemplate, inUse: Boolean, mirrored: Boolean, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.large
    Column(
        Modifier.clip(shape).selectable(inUse, role = Role.RadioButton, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PoseImage(
            pose,
            Modifier.fillMaxWidth().aspectRatio(3f / 4f)
                .then(if (inUse) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape).padding(5.dp) else Modifier),
            shape = if (inUse) MaterialTheme.shapes.medium else shape,
            mirrored = mirrored,
            label = null,
        )
        Text(
            pose.name,
            Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, bottom = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ------------------------------------------------------------------ photoshoot

/** Many photos in a row without touching the phone. */
@Composable
internal fun PhotoshootSheet(initial: TimerOption.Photoshoot?, onSet: (TimerOption.Photoshoot) -> Unit, onDismiss: () -> Unit) =
    FullSheet(onDismiss) { PhotoshootOptions(initial, onSet) }

@Composable
internal fun PhotoshootOptions(initial: TimerOption.Photoshoot?, onSet: (TimerOption.Photoshoot) -> Unit) {
    var shots by remember { mutableIntStateOf(initial?.shots ?: 5) }
    var interval by remember { mutableIntStateOf(initial?.intervalSeconds ?: 3) }
    Column(
        Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = Dimens.screen, end = Dimens.screen, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Photoshoot", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Text("One photo after another, so you can keep moving. Start it with the shutter.", style = MaterialTheme.typography.bodyLarge)
        Text("How many photos", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        Choices(TimerOption.SHOT_CHOICES, shots, { if (it == 0) "Until I stop" else "$it" }, { shots = it }, weight = { if (it == 0) 2.2f else 1f })
        Text("Time between them", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        Choices(TimerOption.INTERVAL_CHOICES, interval, { "$it s" }, { interval = it })
        Button(
            { onSet(TimerOption.Photoshoot(shots, interval)) },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp),
        ) { Text("Use photoshoot", style = MaterialTheme.typography.titleMedium) }
    }
}
