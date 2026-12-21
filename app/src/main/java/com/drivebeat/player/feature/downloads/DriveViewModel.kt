package com.drivebeat.player.feature.downloads

import android.net.Uri
import android.os.StatFs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drivebeat.player.data.drive.DriveAutoMode
import com.drivebeat.player.data.drive.DriveClient
import com.drivebeat.player.data.drive.DriveConfig
import com.drivebeat.player.data.drive.DriveError
import com.drivebeat.player.data.drive.DriveException
import com.drivebeat.player.data.drive.DriveFolder
import com.drivebeat.player.data.drive.DriveSync
import com.drivebeat.player.data.drive.SyncStatus
import com.drivebeat.player.domain.model.Connectivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Steps of connecting Drive, then the synced state. */
enum class DriveStep { LOADING, NEED_KEY, NEED_FOLDER, READY }

data class FolderChoice(
    val loading: Boolean = false,
    val folders: List<DriveFolder> = emptyList(),
    val error: DriveError? = null,
)

data class DriveUi(
    val step: DriveStep = DriveStep.LOADING,
    /** Service-account address the user shares the folder with. */
    val accountEmail: String? = null,
    val folder: DriveFolder? = null,
    val status: SyncStatus = SyncStatus(),
    val autoMode: DriveAutoMode = DriveAutoMode.ALWAYS,
    val connectivity: Connectivity = Connectivity.OFFLINE,
    val freeBytes: Long = 0,
    val choice: FolderChoice = FolderChoice(),
    /** Set while picking another folder although one is already chosen. */
    val changingFolder: Boolean = false,
    /** A key that could not be imported. */
    val keyError: Boolean = false,
)

private data class Local(
    val email: String? = null,
    val keyChecked: Boolean = false,
    val choice: FolderChoice = FolderChoice(),
    val changingFolder: Boolean = false,
    val keyError: Boolean = false,
    val freeBytes: Long = 0,
)

class DriveViewModel(
    private val config: DriveConfig,
    private val sync: DriveSync,
    connectivity: Flow<Connectivity>,
) : ViewModel() {
    private val local = MutableStateFlow(Local())

    val ui: StateFlow<DriveUi> =
        combine(local, config.folder, config.autoMode, sync.status, connectivity) { l, folder, mode, status, net ->
            DriveUi(
                step = when {
                    !l.keyChecked -> DriveStep.LOADING
                    l.email == null -> DriveStep.NEED_KEY
                    folder == null || l.changingFolder -> DriveStep.NEED_FOLDER
                    else -> DriveStep.READY
                },
                accountEmail = l.email,
                folder = folder,
                status = status,
                autoMode = mode,
                connectivity = net,
                freeBytes = l.freeBytes,
                choice = l.choice,
                changingFolder = l.changingFolder,
                keyError = l.keyError,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DriveUi())

    init {
        viewModelScope.launch {
            // Also reacts to a key sent over adb by tools/deploy.ps1 while the screen is open.
            config.keyChanges.collect {
                val email = runCatching { config.loadKey()?.clientEmail }.getOrNull()
                local.update { it.copy(email = email, keyChecked = true, keyError = false) }
                if (email != null && config.currentFolder() == null) loadFolders()
            }
        }
        refreshFreeSpace()
    }

    /** Called when the screen is shown and after a sync: storage changes outside this screen too. */
    fun refreshFreeSpace() {
        viewModelScope.launch {
            val free = withContext(Dispatchers.IO) { runCatching { StatFs(sync.dir.parentFile!!.path).availableBytes }.getOrDefault(0) }
            local.update { it.copy(freeBytes = free) }
        }
    }

    fun importKey(uri: Uri) {
        viewModelScope.launch {
            try {
                val email = config.importKey(uri)
                local.update { it.copy(email = email, keyError = false) }
                loadFolders()
            } catch (e: DriveException) {
                local.update { it.copy(keyError = true) }
            }
        }
    }

    fun loadFolders() {
        viewModelScope.launch {
            local.update { it.copy(choice = FolderChoice(loading = true)) }
            val choice = try {
                val key = config.loadKey() ?: throw DriveException(DriveError.NOT_SET_UP)
                FolderChoice(folders = withContext(Dispatchers.IO) { DriveClient(key).sharedFolders() })
            } catch (e: DriveException) {
                FolderChoice(error = e.error)
            }
            local.update { it.copy(choice = choice) }
        }
    }

    fun chooseFolder(folder: DriveFolder) {
        viewModelScope.launch {
            val changed = config.currentFolder()?.id != folder.id
            config.setFolder(folder)
            local.update { it.copy(changingFolder = false) }
            if (changed) {
                sync.forgetLast()
                sync.start()
            }
        }
    }

    fun changeFolder() {
        local.update { it.copy(changingFolder = true) }
        loadFolders()
    }

    fun cancelChangeFolder() = local.update { it.copy(changingFolder = false) }

    fun syncNow(confirmLarge: Boolean = false) {
        sync.start(confirmLarge)
    }

    fun stop() = sync.stop()

    fun setAutoMode(mode: DriveAutoMode) {
        viewModelScope.launch { config.setAutoMode(mode) }
    }

    /** Forgets the key and folder; [removeMusic] also deletes the downloaded songs. */
    fun disconnect(removeMusic: Boolean) {
        viewModelScope.launch {
            sync.stop()
            if (removeMusic) sync.removeAll()
            config.disconnect()
            sync.forgetLast()
            local.update { Local(keyChecked = true) }
            refreshFreeSpace()
        }
    }
}
