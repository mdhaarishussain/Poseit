package com.poseit.app.ui.library

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.poseit.app.data.PoseRepository
import com.poseit.app.pose.PoseTemplate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class SavedUiState(
    val loading: Boolean = true,
    val favorites: List<PoseTemplate> = emptyList(),
    /** The user's own poses, the newest first. */
    val mine: List<PoseTemplate> = emptyList(),
)

class SavedViewModel(private val repository: PoseRepository) : ViewModel() {

    val state: StateFlow<SavedUiState> = combine(repository.allPoses, repository.favorites) { all, favorites ->
        val poses = all.distinctBy { it.id }
        SavedUiState(loading = false, favorites = poses.filter { it.id in favorites }, mine = poses.filter { it.isCustom })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavedUiState())

    fun toggleFavorite(id: String) {
        viewModelScope.launch {
            try {
                repository.toggleFavorite(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("SavedViewModel", "Could not update favourites", e)
            }
        }
    }
}
