package com.poseit.app.data

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.poseit.app.pose.PoseTemplate
import com.poseit.app.pose.io.PoseJson
import com.poseit.app.pose.library.BuiltInPoses
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

private val Context.libraryStore by preferencesDataStore(name = "library")

/**
 * Single source of truth for poses: the built-in library plus the user's own poses
 * (stored as JSON in app-private storage), favourites and recently used poses.
 */
class PoseRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val file = File(context.filesDir, "custom_poses.json")
    private val refs = File(context.filesDir, REFS_DIR)
    private val fileMutex = Mutex()

    private object Keys {
        val favorites = stringSetPreferencesKey("favorites")
        /** Comma-separated, most recent first. */
        val recent = stringPreferencesKey("recent")
    }

    val builtIn: List<PoseTemplate> get() = BuiltInPoses.all

    private val _custom = MutableStateFlow<List<PoseTemplate>>(emptyList())
    val customPoses: StateFlow<List<PoseTemplate>> = _custom.asStateFlow()

    /** Custom poses first (newest first), then the built-in library. */
    val allPoses: Flow<List<PoseTemplate>> = _custom.map { custom -> custom.sortedByDescending { it.createdAt } + builtIn }

    val favorites: Flow<Set<String>> = context.libraryStore.data.map { it[Keys.favorites] ?: emptySet() }

    val recent: Flow<List<String>> = context.libraryStore.data.map { prefs ->
        prefs[Keys.recent]?.split(',')?.filter { it.isNotBlank() } ?: emptyList()
    }

    private val loading = scope.launch { _custom.value = loadCustom() }

    /**
     * The user's own poses, once they are read from the phone. [customPoses] is empty until then, which is no answer for
     * whoever writes them somewhere: the app may just have been started again behind a file picker.
     */
    suspend fun loadedCustomPoses(): List<PoseTemplate> {
        loading.join()
        return _custom.value
    }

    /** Synchronous lookup among built-ins and already-loaded custom poses. */
    fun pose(id: String): PoseTemplate? = _custom.value.firstOrNull { it.id == id } ?: BuiltInPoses.byId(id)

    fun poseFlow(id: String): Flow<PoseTemplate?> = _custom.map { custom -> custom.firstOrNull { it.id == id } ?: BuiltInPoses.byId(id) }

    suspend fun toggleFavorite(id: String) {
        context.libraryStore.edit { prefs ->
            val cur = prefs[Keys.favorites] ?: emptySet()
            prefs[Keys.favorites] = if (id in cur) cur - id else cur + id
        }
    }

    suspend fun markUsed(id: String) {
        context.libraryStore.edit { prefs ->
            val cur = prefs[Keys.recent]?.split(',')?.filter { it.isNotBlank() } ?: emptyList()
            prefs[Keys.recent] = (listOf(id) + cur.filter { it != id }).take(20).joinToString(",")
        }
    }

    suspend fun saveCustom(template: PoseTemplate) = change {
        val before = _custom.value.firstOrNull { it.id == template.id }
        val updated = _custom.value.filter { it.id != template.id } + template
        writeCustom(updated)
        _custom.value = updated
        before?.let { deleteUnusedImages(it, updated) }
    }

    suspend fun deleteCustom(id: String) = change {
        val victim = _custom.value.firstOrNull { it.id == id } ?: return@change
        val updated = _custom.value - victim
        writeCustom(updated)
        _custom.value = updated
        deleteUnusedImages(victim, updated)
        context.libraryStore.edit { prefs ->
            prefs[Keys.favorites]?.let { prefs[Keys.favorites] = it - id }
            prefs[Keys.recent]?.let { recent ->
                prefs[Keys.recent] = recent.split(',').filter { it.isNotBlank() && it != id }.joinToString(",")
            }
        }
    }

    /** One change at a time, never before the poses are read, and never half: leaving the screen doesn't stop it. */
    private suspend fun change(block: suspend () -> Unit) {
        loading.join()
        fileMutex.withLock { withContext(NonCancellable) { block() } }
    }

    /**
     * Removes the photo and outline of [former] that were copied into the app's folder, unless one of [poses] still uses
     * them: an imported copy of a pose has the same image paths.
     */
    private suspend fun deleteUnusedImages(former: PoseTemplate, poses: List<PoseTemplate>) = withContext(Dispatchers.IO) {
        val used = poses.flatMap { it.images }.toSet()
        val folder = runCatching { refs.canonicalPath + File.separator }.getOrNull() ?: return@withContext
        former.images.distinct()
            .filter { it !in used && runCatching { File(it).canonicalPath.startsWith(folder) }.getOrDefault(false) }
            .forEach { runCatching { File(it).delete() } }
    }

    private val PoseTemplate.images: List<String> get() = listOfNotNull(referenceImage, outlineImage)

    private suspend fun loadCustom(): List<PoseTemplate> = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            if (!file.exists()) return@withLock emptyList()
            val content = readCustom() ?: readCustom() ?: PoseJson.Content(emptyList(), complete = false)
            // The next save replaces the file; what it holds must not be lost with it.
            if (!content.complete) keepDamagedFile()
            content.poses.map { it.copy(referenceImage = imageHere(it.referenceImage), outlineImage = imageHere(it.outlineImage)) }
        }
    }

    /** Null when the storage gives an error, which can pass. */
    private fun readCustom(): PoseJson.Content? = try {
        PoseJson.read(file.readText())
    } catch (e: IOException) {
        Log.e(TAG, "Could not read custom poses", e)
        null
    }

    private fun keepDamagedFile() {
        // Once per damaged file, however often the app starts, and a second one doesn't replace the first copy.
        val copies = file.parentFile?.listFiles().orEmpty().filter { it.name.endsWith(DAMAGED) }
        if (runCatching { file.readBytes().let { now -> copies.any { it.readBytes().contentEquals(now) } } }.getOrDefault(false)) return
        val copy = File(file.parentFile, if (copies.isEmpty()) DAMAGED else "${System.currentTimeMillis()}-$DAMAGED")
        Log.e(TAG, "Some custom poses can't be read; keeping the file as ${copy.name}")
        try {
            file.copyTo(copy, overwrite = true)
        } catch (e: IOException) {
            Log.e(TAG, "Could not copy it", e)
            file.renameTo(copy)
        }
    }

    /**
     * Where an image of a pose is on this phone: in another folder after a move from an older phone, and nowhere (null)
     * after a restore from the cloud, whose backup leaves the photos out.
     */
    private fun imageHere(path: String?): String? {
        val saved = File(path ?: return null)
        return listOf(saved, File(refs, saved.name)).firstOrNull { it.isFile }?.absolutePath
    }

    /** Writes a new file, waits until it is really on the storage, and only then puts it in place of the old one. */
    private suspend fun writeCustom(list: List<PoseTemplate>) = withContext(Dispatchers.IO) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        val bytes = PoseJson.encode(list).toByteArray()
        try {
            tmp.writeSynced(bytes)
            if (!tmp.renameTo(file)) file.writeSynced(bytes)
        } finally {
            tmp.delete()
        }
    }

    private fun File.writeSynced(bytes: ByteArray) = FileOutputStream(this).use {
        it.write(bytes)
        it.fd.sync()
    }

    private companion object {
        const val TAG = "PoseRepository"

        /** The last pose file that could not be read completely. */
        const val DAMAGED = "custom_poses.bad.json"

        /** Folder under filesDir holding the reference photos and outlines of photo-based poses. */
        const val REFS_DIR = "refs"
    }
}
