package com.poseit.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.PoseCategory
import com.poseit.app.ui.components.MainButton
import com.poseit.app.ui.create.PoseForm
import com.poseit.app.ui.theme.Dimens

/** Name the drawn pose and save it. What was entered stays when the sheet is closed to go on drawing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SaveSheet(viewModel: PoseEditorViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        contentWindowInsets = { BottomSheetDefaults.modalWindowInsets.union(WindowInsets.ime) },
    ) {
        val base = viewModel.base
        val own = viewModel.canOverwriteBase
        val name = viewModel.draftName ?: viewModel.suggestedName
        val category = viewModel.draftCategory ?: base?.takeIf { own }?.category ?: PoseCategory.CUSTOM
        val tags = viewModel.draftTags ?: base?.tags.orEmpty()
        Column {
            // The form scrolls, the buttons stay in reach.
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Text(
                    "Save pose",
                    Modifier.padding(horizontal = Dimens.screen).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                if (!own) {
                    Text(
                        if (base == null) "You'll find it in Saved, with your own poses." else "It goes to your own poses. The original stays as it is.",
                        Modifier.padding(horizontal = Dimens.screen).padding(top = 4.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PoseForm(
                    modifier = Modifier.padding(top = 16.dp),
                    name = name,
                    suggestedName = viewModel.suggestedName,
                    onName = viewModel::updateDraftName,
                    category = category,
                    onCategory = viewModel::updateDraftCategory,
                    tags = tags,
                    onTags = viewModel::updateDraftTags,
                )
            }
            Column(Modifier.padding(Dimens.screen), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MainButton(
                    text = if (viewModel.saving) "Saving" else if (own) "Save changes" else "Save pose",
                    onClick = { viewModel.save(name, category, tags, asNew = !own) },
                    enabled = !viewModel.saving,
                )
                if (own) {
                    TextButton(
                        { viewModel.save(name, category, tags, asNew = true) },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        enabled = !viewModel.saving,
                    ) { Text("Save as a new pose") }
                }
            }
        }
    }
}
