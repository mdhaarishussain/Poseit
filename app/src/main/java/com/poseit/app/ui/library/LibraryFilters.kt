package com.poseit.app.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.poseit.app.pose.PoseCategory
import com.poseit.app.ui.components.MainButton
import com.poseit.app.ui.components.PoseitIcons
import com.poseit.app.ui.components.Sym
import com.poseit.app.ui.theme.Dimens
import kotlinx.coroutines.launch

/** The search field in place of the top bar; the grid below shows the results as you type. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PoseSearchBar(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Just opened: type right away. Back from a pose with a search still on: leave the keyboard down.
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    SearchBar(
        inputField = {
            SearchBarDefaults.InputField(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = { keyboard?.hide() },
                expanded = false,
                onExpandedChange = {},
                modifier = Modifier.focusRequester(focus),
                placeholder = { Text("Try “wall” or “sitting”") },
                leadingIcon = { IconButton(onClose, shapes = IconButtonDefaults.shapes()) { Sym(PoseitIcons.ArrowBack, "Close search") } },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton({ onQueryChange("") }, shapes = IconButtonDefaults.shapes()) { Sym(PoseitIcons.Close, "Clear text") }
                    }
                },
            )
        },
        expanded = false,
        onExpandedChange = {},
        modifier = Modifier.fillMaxWidth().padding(start = Dimens.screen, end = Dimens.screen, bottom = 4.dp),
    ) {}
}

/** The categories, always in reach while the grid scrolls, and the button to the other filters. */
@Composable
internal fun CategoryRow(
    filter: LibraryFilter,
    categories: List<PoseCategory>,
    onFilterChange: (LibraryFilter) -> Unit,
    onOpenFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val chosen = filter.category?.let { categories.indexOf(it) + 1 } ?: 0
    var shown by rememberSaveable { mutableIntStateOf(chosen) }
    LaunchedEffect(chosen) {
        // The chosen chip with the one before it, so there is always a next one to tap; also when it wasn't chosen here
        // but by "Clear filters". Not when the row only comes back.
        if (chosen != shown) list.animateScrollToItem((chosen - 1).coerceAtLeast(0))
        shown = chosen
    }
    Row(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(
            Modifier.weight(1f),
            state = list,
            contentPadding = PaddingValues(start = Dimens.screen, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "all") { ChoiceChip("All", filter.category == null) { onFilterChange(filter.copy(category = null)) } }
            items(categories, key = { it.name }) { category ->
                ChoiceChip(category.label, filter.category == category) { onFilterChange(filter.copy(category = category)) }
            }
        }
        FilterButton(filter.sheetCount, onOpenFilters)
    }
}

@Composable
private fun FilterButton(count: Int, onClick: () -> Unit) {
    Box(Modifier.padding(start = 4.dp, end = 12.dp)) {
        FilledTonalIconButton(onClick, shapes = IconButtonDefaults.shapes()) {
            Sym(PoseitIcons.Tune, if (count > 0) "Filters, $count on" else "Filters")
        }
        if (count > 0) {
            Badge(
                // The button says it too.
                Modifier.align(Alignment.TopEnd).clearAndSetSemantics {},
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Text("$count") }
        }
    }
}

@Composable
private fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text) },
        leadingIcon = if (selected) ({ Sym(PoseitIcons.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
    )
}

/** "12 poses" and, while filters are on, the way to get rid of them. */
@Composable
internal fun ResultCount(count: Int, onClear: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            poses(count),
            Modifier.weight(1f).padding(start = 4.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onClear != null) TextButton(onClear, shapes = ButtonDefaults.shapes()) { Text("Clear filters") }
    }
}

private fun poses(count: Int) = if (count == 1) "1 pose" else "$count poses"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilterSheet(state: LibraryUiState, onFilterChange: (LibraryFilter) -> Unit, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        FilterChoices(state, onFilterChange) {
            scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
        }
    }
}

/** The inside of the sheet. A tap filters at once; the button closes the sheet and says how many poses are left. */
@Composable
internal fun ColumnScope.FilterChoices(state: LibraryUiState, onFilterChange: (LibraryFilter) -> Unit, onDone: () -> Unit) {
    val filter = state.filter
    Row(Modifier.padding(start = 24.dp, end = 12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Filters", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        if (filter.sheetCount > 0) {
            TextButton(
                { onFilterChange(LibraryFilter(category = filter.category)) },
                shapes = ButtonDefaults.shapes(),
            ) { Text("Clear") }
        }
    }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
        Choices("Who’s in the photo", PeopleFilter.entries, { it.label }, filter.people) { onFilterChange(filter.copy(people = it)) }
        Choices("Where you are", state.places, { it.label }, filter.place) {
            onFilterChange(filter.copy(place = if (it == filter.place) null else it))
        }
        Choices("Mood", state.moods, { it.label }, filter.mood) {
            onFilterChange(filter.copy(mood = if (it == filter.mood) null else it))
        }
    }
    MainButton(
        text = if (state.poses.isEmpty()) "No poses match" else "Show ${poses(state.poses.size)}",
        onClick = onDone,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 16.dp),
        enabled = state.poses.isNotEmpty(),
    )
}

@Composable
private fun <T> Choices(title: String, options: List<T>, label: (T) -> String, selected: T?, onSelect: (T) -> Unit) {
    if (options.isEmpty()) return
    Text(title, Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (option in options) ChoiceChip(label(option), option == selected) { onSelect(option) }
    }
}
