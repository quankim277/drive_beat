package com.drivebeat.player.data.drive

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.driveStore by preferencesDataStore("drive")

/** When the app syncs on its own. Phone hotspots often count as unmetered, so ALWAYS is the default. */
enum class DriveAutoMode { OFF, UNMETERED, ALWAYS }

/**
 * Where the service-account key and the chosen folder are kept. The key lives in no_backup, so
 * Android backup never copies it off the box.
 */
class DriveConfig(private val context: Context) {
    private val store = context.driveStore
    private val keyFile get() = File(context.noBackupFilesDir, "drive-key.json")
    private val _keyChanges = MutableStateFlow(0)

    /** Ticks whenever the key is imported or removed, also from outside the screen (adb). */
    val keyChanges: StateFlow<Int> = _keyChanges.asStateFlow()

    /** Chosen folder, null until one is picked. */
    val folder: Flow<DriveFolder?> = store.data.map { p ->
        val id = p[FOLDER_ID] ?: return@map null
        DriveFolder(id, p[FOLDER_NAME].orEmpty())
    }

    suspend fun currentFolder(): DriveFolder? = folder.first()

    val autoMode: Flow<DriveAutoMode> = store.data.map { p ->
        DriveAutoMode.entries.find { it.name == p[AUTO_MODE] } ?: DriveAutoMode.ALWAYS
    }

    suspend fun setAutoMode(mode: DriveAutoMode) { store.edit { it[AUTO_MODE] = mode.name } }

    /**
     * The last finished run. A run that was still marked as going when the process died (power cut,
     * reboot) comes back as [DriveError.INTERRUPTED], so it is picked up again at once.
     */
    suspend fun lastResult(): SyncResult? = store.data.first().let { p ->
        p[RUNNING_SINCE]?.let { since -> return interruptedResult(since, p[LAST_PENDING] ?: 0) }
        val at = p[LAST_AT] ?: return null
        SyncResult(
            finishedAtMs = at,
            downloaded = p[LAST_DOWNLOADED] ?: 0,
            moved = p[LAST_MOVED] ?: 0,
            deleted = p[LAST_DELETED] ?: 0,
            failed = p[LAST_FAILED] ?: 0,
            error = DriveError.entries.find { it.name == p[LAST_ERROR] },
            pendingBytes = p[LAST_PENDING] ?: 0,
        )
    }

    suspend fun saveResult(r: SyncResult) {
        store.edit {
            it[LAST_AT] = r.finishedAtMs
            it[LAST_DOWNLOADED] = r.downloaded
            it[LAST_MOVED] = r.moved
            it[LAST_DELETED] = r.deleted
            it[LAST_FAILED] = r.failed
            it.setOrRemove(LAST_ERROR, r.error?.name)
            it[LAST_PENDING] = r.pendingBytes
            it.remove(RUNNING_SINCE)
        }
    }

    /** Kept until the run saves its result or is stopped: still there at start means it was cut off. */
    suspend fun markRunning(sinceMs: Long) { store.edit { it[RUNNING_SINCE] = sinceMs } }

    /** A run stopped on purpose (Stop button, other folder) is not an interruption. */
    suspend fun clearRunning() { store.edit { it.remove(RUNNING_SINCE) } }

    private fun <T> MutablePreferences.setOrRemove(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else set(key, value)
    }

    fun hasKey(): Boolean = keyFile.exists()

    /** Null when no key was imported. Throws [DriveException] when the stored key is unreadable. */
    suspend fun loadKey(): ServiceAccountKey? = withContext(Dispatchers.IO) {
        if (!keyFile.exists()) null else ServiceAccountKey.parse(keyFile.readText())
    }

    /** Checks [uri] is a service-account key, then keeps a private copy. Returns its account email. */
    suspend fun importKey(uri: Uri): String = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            ?: throw DriveException(DriveError.BAD_KEY)
        importKey(text)
    }

    suspend fun importKey(json: String): String = withContext(Dispatchers.IO) {
        val key = ServiceAccountKey.parse(json)
        val tmp = File(keyFile.path + ".tmp")
        tmp.writeText(json)
        if (!tmp.renameTo(keyFile)) throw DriveException(DriveError.BAD_KEY)
        _keyChanges.update { it + 1 }
        key.clientEmail
    }

    suspend fun setFolder(folder: DriveFolder) {
        store.edit {
            if (it[FOLDER_ID] != folder.id) for (key in LAST_KEYS) it.remove(key)
            it[FOLDER_ID] = folder.id
            it[FOLDER_NAME] = folder.name
        }
    }

    /** Forgets the key and folder. Downloaded music stays until [DriveSync.removeAll]. */
    suspend fun disconnect() {
        withContext(Dispatchers.IO) { keyFile.delete() }
        store.edit { it.clear() }
        _keyChanges.update { it + 1 }
    }

    private companion object {
        val FOLDER_ID = stringPreferencesKey("folder_id")
        val FOLDER_NAME = stringPreferencesKey("folder_name")
        val AUTO_MODE = stringPreferencesKey("auto_mode")
        val LAST_AT = longPreferencesKey("last_at")
        val LAST_DOWNLOADED = intPreferencesKey("last_downloaded")
        val LAST_MOVED = intPreferencesKey("last_moved")
        val LAST_DELETED = intPreferencesKey("last_deleted")
        val LAST_FAILED = intPreferencesKey("last_failed")
        val LAST_ERROR = stringPreferencesKey("last_error")
        val LAST_PENDING = longPreferencesKey("last_pending")
        val RUNNING_SINCE = longPreferencesKey("running_since")
        val LAST_KEYS: List<Preferences.Key<*>> =
            listOf(LAST_AT, LAST_DOWNLOADED, LAST_MOVED, LAST_DELETED, LAST_FAILED, LAST_ERROR, LAST_PENDING, RUNNING_SINCE)
    }
}
