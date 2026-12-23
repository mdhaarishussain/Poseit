package com.poseit.app.ui.create

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.poseit.app.data.PoseRepository
import com.poseit.app.pose.Joint
import com.poseit.app.pose.PoseCategory
import com.poseit.app.pose.PoseTag
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.Skeleton
import com.poseit.app.pose.io.CustomPoseFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/** Where the "create from photo" flow is. */
enum class CreateStep { CHOOSE, OPENING, FINDING, PROBLEM, REVIEW }

/** Why there is no pose to review. */
enum class CreateProblem { UNREADABLE, NOBODY, CUT_OFF, NO_TRACKING }

internal data class CreateUiState(
    val step: CreateStep = CreateStep.CHOOSE,
    val problem: CreateProblem? = null,
    /** The picked photo, upright and downscaled. */
    val photo: Bitmap? = null,
    /** Who was found, ordered left to right. */
    val people: List<PhotoPerson> = emptyList(),
    /** Indices into [people] that will be saved; never empty in the review. */
    val selected: Set<Int> = emptySet(),
    /** The selected people cut out of [photo], see [PhotoPeople.cutout]; null when that isn't possible. */
    val cutout: Bitmap? = null,
    /** Being saved, or saved and about to leave the screen. */
    val saving: Boolean = false,
) {
    val imageAspect: Float get() = photo?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: (3f / 4f)
    val selectedPeople: List<PhotoPerson> get() = selected.sorted().mapNotNull { people.getOrNull(it) }
}

sealed interface CreateEvent {
    data class Saved(val id: String) : CreateEvent
    data class Message(val text: String) : CreateEvent
}

/** Longest name a pose the user makes can have. */
internal const val POSE_NAME_MAX_LENGTH = 40

/**
 * Pick a photo -> decode it upright -> find up to 4 people in it (MediaPipe, accurate model) -> let the user choose who
 * to keep and name the pose -> save the reference JPEG, the outline PNG and the custom template.
 *
 * The photo (as a copy in the cache folder, since the picker's permission to read it may end), who was chosen, the name
 * and the choices also go into [savedState], so they are still there when the phone closed the app in the background.
 *
 * @param findPeople see [PhotoPeople.find]; replaced in tests, which have no native libraries
 */
class CreateFromPhotoViewModel internal constructor(
    context: Context,
    private val poseRepository: PoseRepository,
    private val findPeople: (Bitmap) -> List<PhotoPerson>?,
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    constructor(context: Context, poseRepository: PoseRepository, savedState: SavedStateHandle) :
        this(context, poseRepository, { PhotoPeople.find(context.applicationContext, it, MAX_PEOPLE) }, savedState)

    private val appContext = context.applicationContext

    internal var state by mutableStateOf(CreateUiState())
        private set

    private var nameState by mutableStateOf(savedState.get<String>(KEY_NAME).orEmpty())
    var name: String
        get() = nameState
        set(value) {
            nameState = value
            savedState[KEY_NAME] = value
        }

    private var categoryState by mutableStateOf(
        savedState.get<String>(KEY_CATEGORY)?.let { stored -> PoseCategory.entries.firstOrNull { it.name == stored } } ?: PoseCategory.CUSTOM,
    )
    var category: PoseCategory
        get() = categoryState
        set(value) {
            categoryState = value
            savedState[KEY_CATEGORY] = value.name
        }

    private var tagsState by mutableStateOf(
        savedState.get<ArrayList<String>>(KEY_TAGS).orEmpty().mapNotNull { stored -> PoseTag.entries.firstOrNull { it.name == stored } }.toSet(),
    )
    var tags: Set<PoseTag>
        get() = tagsState
        set(value) {
            tagsState = value
            savedState[KEY_TAGS] = ArrayList(value.map { it.name })
        }

    /** The name a pose gets when the field is left empty. */
    var suggestedName by mutableStateOf("")
        private set

    private val _events = Channel<CreateEvent>(Channel.BUFFERED)
    val events: Flow<CreateEvent> = _events.receiveAsFlow()

    private var analyzeJob: Job? = null
    private var cutoutJob: Job? = null

    init {
        savedState.get<String>(KEY_PHOTO)?.let { copy ->
            analyze {
                state = CreateUiState(step = CreateStep.OPENING)
                val photo = withContext(Dispatchers.IO) { PhotoLoader.loadUpright(appContext, Uri.fromFile(File(copy)), MAX_SIDE) }
                if (photo == null) {
                    // The phone has emptied the cache since: back to choosing a photo, which also cancels this.
                    reset()
                    awaitCancellation()
                }
                photo
            }
        }
    }

    fun onPhotoPicked(uri: Uri) {
        forgetPhoto()
        analyze {
            state = CreateUiState(step = CreateStep.OPENING)
            val photo = withContext(Dispatchers.IO) { PhotoLoader.loadUpright(appContext, uri, MAX_SIDE) }
            if (photo != null) savedState[KEY_PHOTO] = withContext(Dispatchers.IO) { copyToCache(photo) }
            photo
        }
    }

    private fun copyToCache(photo: Bitmap): String? {
        val folder = File(appContext.cacheDir, "create")
        // Left behind when the phone closed the app and nobody came back.
        folder.listFiles().orEmpty().forEach { it.delete() }
        val copy = File(folder, "${UUID.randomUUID()}.jpg")
        return copy.path.takeIf { PhotoLoader.write(photo, copy, Bitmap.CompressFormat.JPEG, COPY_QUALITY) }
    }

    private fun forgetPhoto() {
        savedState.remove<String>(KEY_PHOTO)?.let { File(it).delete() }
        savedState.remove<IntArray>(KEY_SELECTED)
    }

    override fun onCleared() = forgetPhoto()

    /** Looks at the same photo again, after body tracking failed. */
    fun retry() {
        val photo = state.photo ?: return
        analyze { photo }
    }

    private fun analyze(open: suspend () -> Bitmap?) {
        analyzeJob?.cancel()
        cutoutJob?.cancel()
        analyzeJob = viewModelScope.launch {
            val photo = open()
            if (photo == null) {
                state = CreateUiState(step = CreateStep.PROBLEM, problem = CreateProblem.UNREADABLE)
                return@launch
            }
            state = CreateUiState(step = CreateStep.FINDING, photo = photo)
            val found = withContext(Dispatchers.Default) { findPeople(photo) }
            val people = found.orEmpty().filter { it.skeleton.isUsable() }.sortedBy { centerX(it.skeleton) }.take(MAX_PEOPLE)
            val problem = when {
                found == null -> CreateProblem.NO_TRACKING
                found.isEmpty() -> CreateProblem.NOBODY
                people.isEmpty() -> CreateProblem.CUT_OFF
                else -> null
            }
            if (problem != null) {
                state = CreateUiState(step = CreateStep.PROBLEM, problem = problem, photo = photo)
                return@launch
            }
            // The choice from before the app was closed, or everyone.
            val chosen = savedState.get<IntArray>(KEY_SELECTED)?.filter { it in people.indices }.orEmpty().ifEmpty { people.indices }.toSet()
            val cutout = withContext(Dispatchers.Default) { cutout(photo, people.filterIndexed { i, _ -> i in chosen }) }
            poseRepository.loadedCustomPoses()
            suggestedName = nextDefaultName()
            if (name.isBlank()) name = suggestedName
            state = CreateUiState(step = CreateStep.REVIEW, photo = photo, people = people, selected = chosen, cutout = cutout)
        }
    }

    /** Back to choosing a photo. */
    fun reset() {
        analyzeJob?.cancel()
        cutoutJob?.cancel()
        forgetPhoto()
        state = CreateUiState()
    }

    fun togglePerson(index: Int) {
        val s = state
        val photo = s.photo ?: return
        if (s.saving || index !in s.people.indices) return
        val next = if (index in s.selected) s.selected - index else s.selected + index
        // At least one person has to stay selected.
        if (next.isEmpty()) return
        savedState[KEY_SELECTED] = next.toIntArray()
        val changed = s.copy(selected = next)
        state = changed
        cutoutJob?.cancel()
        cutoutJob = viewModelScope.launch {
            val cutout = withContext(Dispatchers.Default) { cutout(photo, changed.selectedPeople) }
            state = state.copy(cutout = cutout)
        }
    }

    fun save() {
        val s = state
        val photo = s.photo ?: return
        val people = s.selectedPeople
        if (s.step != CreateStep.REVIEW || s.saving || people.isEmpty()) return
        val poseName = name.trim().ifEmpty { nextDefaultName() }.take(POSE_NAME_MAX_LENGTH)
        val poseCategory = category
        val poseTags = tags
        state = s.copy(saving = true)
        viewModelScope.launch {
            val id = "custom_" + UUID.randomUUID()
            val refsDir = File(appContext.filesDir, "refs")
            val refFile = File(refsDir, "$id.jpg")
            val outlineFile = File(refsDir, "${id}_outline.png")
            var saved = false
            try {
                val outline = withContext(Dispatchers.Default) { PhotoPeople.outline(people) }
                val outlinePath = withContext(Dispatchers.IO) {
                    if (!PhotoLoader.write(photo, refFile, Bitmap.CompressFormat.JPEG, JPEG_QUALITY)) {
                        throw IOException("Could not write the reference photo")
                    }
                    // A missing outline is fine: the drawn figure and the photo still work as guides.
                    outline?.takeIf { PhotoLoader.write(it, outlineFile, Bitmap.CompressFormat.PNG, 100) }?.let { outlineFile.absolutePath }
                }
                val template: PoseTemplate = CustomPoseFactory.fromDetection(
                    id = id,
                    name = poseName,
                    category = poseCategory,
                    people = people.map { it.skeleton },
                    imageAspect = s.imageAspect,
                    referenceImage = refFile.absolutePath,
                    createdAt = System.currentTimeMillis(),
                ).copy(outlineImage = outlinePath, tags = poseTags)
                check(template.figures.any { it.points.isNotEmpty() }) { "No usable joints in the detection" }
                poseRepository.saveCustom(template)
                saved = true
                _events.send(CreateEvent.Saved(id))
            } catch (e: CancellationException) {
                if (!saved) cleanup(refFile, outlineFile)
                throw e
            } catch (e: Exception) {
                saveFailed(e, refFile, outlineFile)
            } catch (e: OutOfMemoryError) {
                saveFailed(e, refFile, outlineFile)
            }
        }
    }

    private suspend fun saveFailed(error: Throwable, vararg files: File) {
        Log.e(TAG, "Could not save pose from photo", error)
        cleanup(*files)
        state = state.copy(saving = false)
        _events.send(CreateEvent.Message("Couldn't save the pose. Try again."))
    }

    private fun cleanup(vararg files: File) {
        files.forEach { runCatching { it.delete() } }
    }

    private fun cutout(photo: Bitmap, people: List<PhotoPerson>): Bitmap? = try {
        PhotoPeople.cutout(photo, people)
    } catch (e: OutOfMemoryError) {
        Log.w(TAG, "Not enough memory for the cut-out", e)
        null
    }

    private fun nextDefaultName(): String {
        val custom = poseRepository.customPoses.value
        val names = custom.map { it.name.lowercase() }.toSet()
        var n = custom.size + 1
        while ("my pose $n" in names) n++
        return "My pose $n"
    }

    private fun centerX(s: Skeleton): Float {
        val torso = listOf(Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER, Joint.LEFT_HIP, Joint.RIGHT_HIP).mapNotNull { s[it] }
        val pts = torso.ifEmpty { s.points.values.toList() }
        return if (pts.isEmpty()) 0.5f else pts.map { it.x }.average().toFloat()
    }

    companion object {
        const val MAX_PEOPLE = 4
        private const val MAX_SIDE = 1600
        private const val JPEG_QUALITY = 90
        private const val COPY_QUALITY = 95
        private const val KEY_PHOTO = "create.photo"
        private const val KEY_SELECTED = "create.selected"
        private const val KEY_NAME = "create.name"
        private const val KEY_CATEGORY = "create.category"
        private const val KEY_TAGS = "create.tags"
        private const val TAG = "CreateFromPhoto"
    }
}

/** Fewest clearly visible joints that make a pose. */
private const val MIN_VISIBLE_JOINTS = 4

/** Whether enough of someone can be seen to copy them: a face alone, or a stray arm, is no pose. */
private fun Skeleton.isUsable(): Boolean {
    val seen = visibleJoints()
    return seen.size >= MIN_VISIBLE_JOINTS && (Joint.LEFT_SHOULDER in seen || Joint.RIGHT_SHOULDER in seen)
}

/** The joints the photo really shows (and the saved pose will have). */
internal fun Skeleton.visibleJoints(): Set<Joint> = points.keys.filterTo(mutableSetOf()) { isVisible(it, CustomPoseFactory.MIN_VISIBILITY) }
