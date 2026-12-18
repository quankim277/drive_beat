package com.drivebeat.player.data.drive

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.driveStore by preferencesDataStore("drive")

/**
 * Where the service-account key and the chosen folder are kept. The key lives in no_backup, so
 * Android backup never copies it off the box.
 */
class DriveConfig(private val context: Context) {
    private val store = context.driveStore
    private val keyFile get() = File(context.noBackupFilesDir, "drive-key.json")

    /** Chosen folder, null until one is picked. */
    val folder: Flow<DriveFolder?> = store.data.map { p ->
        val id = p[FOLDER_ID] ?: return@map null
        DriveFolder(id, p[FOLDER_NAME].orEmpty())
    }

    suspend fun currentFolder(): DriveFolder? = folder.first()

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
        key.clientEmail
    }

    suspend fun setFolder(folder: DriveFolder) {
        store.edit {
            it[FOLDER_ID] = folder.id
            it[FOLDER_NAME] = folder.name
        }
    }

    /** Forgets the key and folder. Downloaded music stays until [DriveSync.removeAll]. */
    suspend fun disconnect() {
        withContext(Dispatchers.IO) { keyFile.delete() }
        store.edit { it.clear() }
    }

    private companion object {
        val FOLDER_ID = stringPreferencesKey("folder_id")
        val FOLDER_NAME = stringPreferencesKey("folder_name")
    }
}
