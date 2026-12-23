package com.poseit.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A few short choices, all in view, of which one is on: connected buttons that share the width.
 *
 * @param weight gives a longer label more of the width
 * @param spoken what screen readers say for a choice whose label is short ("3 s")
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ChoiceButtons(
    choices: List<T>,
    chosen: T,
    label: (T) -> String,
    onChoose: (T) -> Unit,
    modifier: Modifier = Modifier,
    weight: (T) -> Float = { 1f },
    spoken: ((T) -> String)? = null,
) {
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        choices.forEachIndexed { i, choice ->
            ToggleButton(
                checked = choice == chosen,
                onCheckedChange = { onChoose(choice) },
                modifier = Modifier.weight(weight(choice)).heightIn(min = 48.dp).semantics {
                    role = Role.RadioButton
                    if (spoken != null) contentDescription = spoken(choice)
                },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    choices.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                // Five choices share the width of a small phone.
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) { Text(label(choice), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}
