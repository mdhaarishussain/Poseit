package com.poseit.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens

/*
 * The rows of Settings and Credits: Material's segmented list, a group of rows that reads as one card. Each row is
 * handed the shape for its place in the group.
 */

internal typealias ListRow = @Composable (ListItemShapes) -> Unit

/** A group of [rows], usually under a [title]. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RowGroup(title: String?, rows: List<ListRow>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = Dimens.screen), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        if (title != null) GroupTitle(title)
        rows.forEachIndexed { i, row -> row(ListItemDefaults.segmentedShapes(i, rows.size)) }
    }
}

@Composable
internal fun GroupTitle(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier.padding(bottom = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.primary,
)

@Composable
internal fun rowColor(): Color = MaterialTheme.colorScheme.surfaceContainer

/** A row that opens or does something. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ActionRow(
    title: String,
    shapes: ListItemShapes,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    enabled: Boolean = true,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) = SegmentedListItem(
    onClick = onClick,
    shapes = shapes,
    modifier = modifier,
    enabled = enabled,
    leadingContent = leading,
    trailingContent = trailing,
    supportingContent = text?.let { { Text(it) } },
    verticalAlignment = Alignment.CenterVertically,
    colors = ListItemDefaults.segmentedColors(containerColor = rowColor(), disabledContainerColor = rowColor()),
) { Text(title) }

/** A row that only says something. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun InfoRow(title: String, shapes: ListItemShapes, modifier: Modifier = Modifier, text: String? = null) =
    Surface(modifier.fillMaxWidth(), shape = shapes.shape, color = rowColor()) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = text?.let { { Text(it) } },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }

/** Something that is on or off; the whole row is the switch. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SwitchRow(title: String, shapes: ListItemShapes, checked: Boolean, onChange: (Boolean) -> Unit, text: String? = null) =
    SegmentedListItem(
        onClick = { onChange(!checked) },
        shapes = shapes,
        modifier = Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                thumbContent = if (checked) ({ Sym(PoseitIcons.Check, null, Modifier.size(SwitchDefaults.IconSize)) }) else null,
            )
        },
        supportingContent = text?.let { { Text(it) } },
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(containerColor = rowColor()),
    ) { Text(title) }

/**
 * One of a few: the choices are connected buttons under the title.
 *
 * @param spoken what screen readers say for a choice whose label is short ("3 s")
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun <T> ChoiceRow(
    title: String,
    shapes: ListItemShapes,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    text: String? = null,
    spoken: ((T) -> String)? = null,
    trailing: @Composable (() -> Unit)? = null,
) = Surface(Modifier.fillMaxWidth(), shape = shapes.shape, color = rowColor()) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Set like Material's list item, which would leave a gap above the buttons.
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            trailing?.invoke()
        }
        Row(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            options.forEachIndexed { i, option ->
                ToggleButton(
                    checked = option == selected,
                    onCheckedChange = { onSelect(option) },
                    modifier = Modifier.weight(1f).semantics {
                        role = Role.RadioButton
                        if (spoken != null) contentDescription = spoken(option)
                    },
                    shapes = when (i) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                    // Five choices share the width of a small phone.
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) { Text(label(option), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}
