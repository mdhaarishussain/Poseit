package com.poseit.app.ui.library

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.poseit.app.data.PoseRepository
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseTag
import com.poseit.app.pose.PoseTemplate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything the Poses screen shows. */
@Immutable
data class LibraryUiState(
    val loading: Boolean = true,
    val filter: LibraryFilter = LibraryFilter(),
    /** The grid: what matches [filter]. */
    val poses: List<PoseTemplate> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val today: List<PoseTemplate> = emptyList(),
    /** Poses used in the camera, the latest first; empty until the first one. */
    val recent: List<PoseTemplate> = emptyList(),
    val categories: List<PoseCategory> = emptyList(),
    val places: List<PoseTag> = emptyList(),
    val moods: List<PoseTag> = emptyList(),
)

class LibraryViewModel(
    private val repository: PoseRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Keeps the search text across process death. */
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    /**
     * The search text lives in snapshot state (not a flow) so the text field updates synchronously while typing;
     * it is fed into the pipeline with [snapshotFlow].
     */
    var query by mutableStateOf(savedState.get<String>(KEY_QUERY).orEmpty())
        private set

    /** Everything but the search text. */
    private val choices = MutableStateFlow(LibraryFilter())

    val state: StateFlow<LibraryUiState> = combine(
        repository.allPoses,
        repository.favorites,
        repository.recent,
        choices,
        snapshotFlow { query },
    ) { allRaw, favorites, recentIds, choices, query ->
        // Custom poses come first, so a (corrupt) custom pose reusing a built-in id wins, like PoseRepository.pose().
        val all = allRaw.distinctBy { it.id }
        val filter = choices.copy(query = query)
        val (places, moods) = LibraryFiltering.placesAndMoods(all)
        LibraryUiState(
            loading = false,
            filter = filter,
            poses = LibraryFiltering.results(all, filter),
            favorites = favorites,
            today = LibraryFiltering.forToday(all, LibraryFiltering.localEpochDay(clock()), firstTime = recentIds.isEmpty()),
            recent = recentIds.distinct().mapNotNull { id -> all.firstOrNull { it.id == id } }.take(MAX_RECENT),
            categories = LibraryFiltering.categories(all),
            places = places,
            moods = moods,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LibraryUiState())

    fun onQueryChange(text: String) {
        query = text
        savedState[KEY_QUERY] = text
    }

    /** Sets everything but the search text, which [onQueryChange] owns. */
    fun onFilterChange(filter: LibraryFilter) {
        choices.value = filter.copy(query = "")
    }

    fun clearFilters() {
        onQueryChange("")
        onFilterChange(LibraryFilter())
    }

    fun toggleFavorite(id: String) {
        viewModelScope.launch {
            try {
                repository.toggleFavorite(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not update favourites", e)
            }
        }
    }

    private companion object {
        const val TAG = "LibraryViewModel"
        const val STOP_TIMEOUT_MS = 5_000L
        const val MAX_RECENT = 10
        const val KEY_QUERY = "library.query"
    }
}
