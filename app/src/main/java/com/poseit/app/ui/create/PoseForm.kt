package com.poseit.app.ui.create

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseTag
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens
import kotlinx.coroutines.delay

/** The one main action at the bottom of a screen or sheet. */
@Composable
internal fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Int? = null, enabled: Boolean = true) {
    Button(onClick, shapes = ButtonDefaults.shapes(), modifier = modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = enabled) {
        if (icon != null) Sym(icon, null, Modifier.padding(end = 8.dp).size(24.dp))
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * What the user can say about a pose they are saving: its name and, folded away because nobody has to fill them in, its
 * category, mood and place.
 *
 * @param suggestedName the name used when the field stays empty
 */
@Composable
internal fun PoseForm(
    name: String,
    suggestedName: String,
    onName: (String) -> Unit,
    category: PoseCategory,
    onCategory: (PoseCategory) -> Unit,
    tags: Set<PoseTag>,
    onTags: (Set<PoseTag>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val details = remember { BringIntoViewRequester() }
    LaunchedEffect(expanded) {
        if (expanded) {
            // Once there is something to scroll to.
            delay(UNFOLD_MS)
            details.bringIntoView()
        }
    }
    Column(modifier) {
        NameField(name, suggestedName, onName)
        ListItem(
            headlineContent = { Text(if (expanded) "Details" else "Add details") },
            supportingContent = { Text("Category, mood and place") },
            trailingContent = { Sym(if (expanded) PoseitIcons.KeyboardArrowUp else PoseitIcons.KeyboardArrowDown, null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier
                .padding(top = 4.dp)
                .clickable(role = Role.Button) { expanded = !expanded }
                .semantics { stateDescription = if (expanded) "Shown" else "Hidden" },
        )
        AnimatedVisibility(expanded) {
            Column(Modifier.bringIntoViewRequester(details).padding(horizontal = Dimens.screen).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                ChipGroup("Category") {
                    for (option in listOf(PoseCategory.CUSTOM) + (PoseCategory.entries - PoseCategory.CUSTOM)) {
                        Chip(option.label, option == category) { onCategory(option) }
                    }
                }
                TagGroup("Mood", PoseTag.entries.filter { !it.isLocation }, tags, onTags)
                TagGroup("Place", PoseTag.entries.filter { it.isLocation }, tags, onTags)
            }
        }
    }
}

private const val UNFOLD_MS = 250L

@Composable
private fun NameField(name: String, suggestedName: String, onName: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = name,
        onValueChange = { onName(it.take(POSE_NAME_MAX_LENGTH)) },
        label = { Text("Name") },
        placeholder = { Text(suggestedName) },
        trailingIcon = if (name.isEmpty()) null else {
            { IconButton({ onName("") }) { Sym(PoseitIcons.Close, "Clear name") } }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.screen),
    )
}

@Composable
private fun TagGroup(title: String, options: List<PoseTag>, selected: Set<PoseTag>, onChange: (Set<PoseTag>) -> Unit) = ChipGroup(title) {
    for (tag in options) Chip(tag.label, tag in selected) { onChange(if (tag in selected) selected - tag else selected + tag) }
}

@Composable
private fun ChipGroup(title: String, chips: @Composable () -> Unit) {
    Column {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) = FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(label) },
    leadingIcon = if (selected) {
        { Sym(PoseitIcons.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
    } else {
        null
    },
)

/** Asks before unsaved work is thrown away. */
@Composable
internal fun LeaveDialog(text: String, onLeave: () -> Unit, onStay: () -> Unit) = AlertDialog(
    onDismissRequest = onStay,
    title = { Text("Leave without saving?") },
    text = { Text(text) },
    confirmButton = { TextButton(onLeave) { Text("Leave") } },
    dismissButton = { TextButton(onStay) { Text("Stay") } },
)
