package com.drivebeat.player

import android.content.Context
import android.net.Uri
import com.drivebeat.player.core.network.ConnectivityMonitor
import com.drivebeat.player.core.permissions.AudioPermission
import com.drivebeat.player.data.database.DriveBeatDatabase
import com.drivebeat.player.data.drive.DriveAutoSync
import com.drivebeat.player.data.drive.DriveConfig
import com.drivebeat.player.data.drive.DriveSync
import com.drivebeat.player.data.drive.driveDir
import com.drivebeat.player.data.source.AudioTagReader
import com.drivebeat.player.data.repository.LastHeardStore
import com.drivebeat.player.data.repository.LibraryRepository
import com.drivebeat.player.data.repository.PlaybackSnapshotStore
import com.drivebeat.player.data.repository.SavedTrackRepository
import com.drivebeat.player.data.repository.SettingsRepository
import com.drivebeat.player.data.source.ArtworkLoader
import com.drivebeat.player.data.source.FolderScanner
import com.drivebeat.player.data.source.Id3TagReader
import com.drivebeat.player.data.source.MediaStoreScanner
import com.drivebeat.player.playback.coordinator.PlaybackCoordinator
import com.drivebeat.player.playback.external.ExternalSessionController
import com.drivebeat.player.playback.external.ResumeController
import com.drivebeat.player.playback.local.LocalPlaybackController
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Hand-written dependency graph; everything here lives as long as the process. */
class AppContainer(context: Context) {
    val audioPermission = AudioPermission(context)
    val connectivity = ConnectivityMonitor(context)
    val settings = SettingsRepository(context)
    val snapshots = PlaybackSnapshotStore(context)
    val artwork = ArtworkLoader(context)
    private val database by lazy { DriveBeatDatabase.create(context) }
    private val id3 by lazy { Id3TagReader(context) }
    private val tagReader by lazy { AudioTagReader(context, id3) }
    val library by lazy {
        LibraryRepository(
            dao = database.libraryDao(),
            mediaStore = MediaStoreScanner(context, id3),
            folders = FolderScanner(context, tagReader),
            permission = audioPermission,
            driveFiles = database.driveFileDao(),
            driveDir = driveDir(context),
        )
    }
    val savedTracks by lazy { SavedTrackRepository(database.savedTrackDao()) }
    val driveConfig = DriveConfig(context)
    val driveSync by lazy {
        DriveSync(
            context, driveConfig, database.driveFileDao(), tagReader, MainScope(),
            // A file that is playing is only deleted by a later run.
            isInUse = { file ->
                val playing = localPlayback.state.value.current?.trackId
                playing != null && library.uriOf(playing) == Uri.fromFile(file).toString()
            },
            onChanged = { library.rescan() },
        )
    }
    val localPlayback = LocalPlaybackController(context)
    val externalSessions = ExternalSessionController(context)
    private val mode = settings.settings.map { it.mode }
    val coordinator = PlaybackCoordinator(localPlayback, externalSessions, connectivity.state, mode, MainScope())
    val resume by lazy {
        ResumeController(
            context, LastHeardStore(context), externalSessions, localPlayback, library, savedTracks, connectivity.state, mode, MainScope(),
        )
    }

    /** True while DriveBeat itself is on screen; the floating bubble is hidden then. */
    val appVisible = MutableStateFlow(false)

    init {
        // Lives as long as the process; the floating bubble keeps the process alive in the car.
        DriveAutoSync(context, driveConfig, driveSync, connectivity.state, MainScope()).start()
    }
}
