package com.poseit.app.ui.gallery

import android.content.IntentSender
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.poseit.app.data.PhotoDeleteResult
import com.poseit.app.data.PhotoRepository
import com.poseit.app.data.SavedPhoto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the grid and the viewer show. */
@Immutable
data class GalleryUiState(
    /** Newest first; photos the user just deleted are already gone from it. */
    val photos: List<SavedPhoto> = emptyList(),
    /** True until the first answer. */
    val loading: Boolean = true,
    /** The photos could not be read, and none are known from before. */
    val failed: Boolean = false,
    /** The photos picked in the grid, or null when nothing is being picked. */
    val selection: Set<Uri>? = null,
) {
    val selected: List<SavedPhoto> get() = selection?.let { picked -> photos.filter { it.uri in picked } }.orEmpty()
}

/** One-off things the screen has to do. */
sealed interface GalleryEvent {
    data class Message(val text: String) : GalleryEvent

    /** [photos] are off the screen but not deleted yet: offer Undo, then call [GalleryViewModel.finishDelete] or [GalleryViewModel.undoDelete]. */
    data class OfferUndo(val photos: List<SavedPhoto>) : GalleryEvent

    /** Launch the system's own question and pass the answer to [GalleryViewModel.onSystemAnswer]. */
    data class AskSystem(val question: IntentSender) : GalleryEvent
}

class GalleryViewModel(private val repository: PhotoRepository) : ViewModel() {

    private data class Loaded(val photos: List<SavedPhoto> = emptyList(), val loading: Boolean = true, val failed: Boolean = false)

    private val loaded = MutableStateFlow(Loaded())

    /** Deleted on screen, still in the phone's gallery: Undo is possible, or the system is being asked. */
    private val hidden = MutableStateFlow<Map<Uri, SavedPhoto>>(emptyMap())
    private val selection = MutableStateFlow<Set<Uri>?>(null)

    private val _events = Channel<GalleryEvent>(Channel.BUFFERED)
    val events: Flow<GalleryEvent> = _events.receiveAsFlow()

    val state: StateFlow<GalleryUiState> = combine(loaded, hidden, selection) { all, gone, picked ->
        val photos = if (gone.isEmpty()) all.photos else all.photos.filter { it.uri !in gone }
        GalleryUiState(photos, all.loading, all.failed && photos.isEmpty(), picked.takeIf { photos.isNotEmpty() })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, GalleryUiState())

    private var refreshJob: Job? = null
    private var systemAnswer: CompletableDeferred<Boolean>? = null

    /** One at a time, so there is never more than one system question on screen. */
    private val deleting = Mutex()

    /** Reads the photos again. The screen calls it each time it comes to the front. */
    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val answer = repository.load()
            loaded.update { before -> Loaded(answer.getOrDefault(before.photos), loading = false, failed = answer.isFailure) }
            // A picked photo may have been deleted elsewhere meanwhile.
            val existing = loaded.value.photos.mapTo(HashSet()) { it.uri }
            selection.update { picked -> picked?.intersect(existing) }
        }
    }

    // ---- picking several ----------------------------------------------------------------------------------------

    fun startSelection(first: SavedPhoto? = null) {
        selection.value = setOfNotNull(first?.uri)
    }

    fun toggle(photo: SavedPhoto) = selection.update { picked ->
        if (picked == null) null else if (photo.uri in picked) picked - photo.uri else picked + photo.uri
    }

    /** Picks all of [photos] (a day), or drops them when they all are picked already. */
    fun toggleAll(photos: List<SavedPhoto>) {
        val uris = photos.mapTo(HashSet()) { it.uri }
        selection.update { picked -> if (picked == null) null else if (picked.containsAll(uris)) picked - uris else picked + uris }
    }

    fun endSelection() {
        selection.value = null
    }

    // ---- deleting -----------------------------------------------------------------------------------------------

    /** The system will ask about [photos] itself, so the screen should not. */
    fun systemAsksFor(photos: List<SavedPhoto>): Boolean = repository.systemAsksToDelete(photos)

    /** Takes [photos] off the screen, with Undo; the system asks first when some are not this install's own. */
    fun delete(photos: List<SavedPhoto>) {
        if (photos.isEmpty()) return
        endSelection()
        val request = repository.deleteRequestFor(photos)
        viewModelScope.launch {
            if (request == null) {
                hidden.update { gone -> gone + photos.associateBy { it.uri } }
                _events.send(GalleryEvent.OfferUndo(photos))
            } else if (deleting.withLock { askSystem(request) }) {
                forget(photos)
                _events.send(GalleryEvent.Message(deletedMessage(photos.size)))
            }
        }
    }

    fun undoDelete(photos: List<SavedPhoto>) = hidden.update { gone -> gone - photos.mapTo(HashSet()) { it.uri } }

    /** Undo is over: deletes [photos] for good. */
    fun finishDelete(photos: List<SavedPhoto>) {
        viewModelScope.launch {
            deleting.withLock {
                val (gone, kept) = photos.filter { it.uri in hidden.value }.partition { deleteForGood(it) }
                forget(gone)
                undoDelete(photos)
                if (kept.isNotEmpty()) _events.send(GalleryEvent.Message(notDeletedMessage(kept.size)))
            }
        }
    }

    private suspend fun deleteForGood(photo: SavedPhoto): Boolean = when (val result = repository.deleteOrRequestConsent(photo)) {
        PhotoDeleteResult.Deleted -> true
        PhotoDeleteResult.Failed -> false
        is PhotoDeleteResult.NeedsConsent -> askSystem(result) && (!result.retryAfterConsent || repository.delete(photo))
    }

    private suspend fun askSystem(request: PhotoDeleteResult.NeedsConsent): Boolean {
        val answer = CompletableDeferred<Boolean>()
        systemAnswer = answer
        _events.send(GalleryEvent.AskSystem(request.intentSender))
        return answer.await()
    }

    fun onSystemAnswer(allowed: Boolean) {
        systemAnswer?.complete(allowed)
        systemAnswer = null
    }

    private fun forget(photos: List<SavedPhoto>) {
        val uris = photos.mapTo(HashSet()) { it.uri }
        loaded.update { it.copy(photos = it.photos.filterNot { photo -> photo.uri in uris }) }
    }

    override fun onCleared() {
        // Undo is no longer possible once the screen is gone: finish what the user asked for outside this scope.
        val leftovers = hidden.value.values.toList()
        if (leftovers.isNotEmpty()) cleanupScope.launch { leftovers.forEach { repository.delete(it) } }
    }

    private companion object {
        val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

/** "1 photo", "12 photos". */
internal fun photoCount(count: Int): String = if (count == 1) "1 photo" else "$count photos"

internal fun deletedMessage(count: Int): String = if (count == 1) "Photo deleted" else "$count photos deleted"

private fun notDeletedMessage(count: Int): String =
    if (count == 1) "That photo couldn't be deleted. Try it in your gallery app." else "$count photos couldn't be deleted. Try it in your gallery app."
