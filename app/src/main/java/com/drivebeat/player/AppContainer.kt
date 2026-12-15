package com.drivebeat.player

import android.content.Context
import com.drivebeat.player.core.network.ConnectivityMonitor
import com.drivebeat.player.core.permissions.AudioPermission
import com.drivebeat.player.data.database.DriveBeatDatabase
import com.drivebeat.player.data.repository.LibraryRepository
import com.drivebeat.player.data.repository.PlaybackSnapshotStore
import com.drivebeat.player.data.repository.SettingsRepository
import com.drivebeat.player.data.source.ArtworkLoader
import com.drivebeat.player.data.source.FolderScanner
import com.drivebeat.player.data.source.Id3TagReader
import com.drivebeat.player.data.source.MediaStoreScanner
import com.drivebeat.player.playback.local.LocalPlaybackController
import kotlinx.coroutines.flow.MutableStateFlow

/** Hand-written dependency graph; everything here lives as long as the process. */
class AppContainer(context: Context) {
    val audioPermission = AudioPermission(context)
    val connectivity = ConnectivityMonitor(context)
    val settings = SettingsRepository(context)
    val snapshots = PlaybackSnapshotStore(context)
    val artwork = ArtworkLoader(context)
    val library by lazy {
        val id3 = Id3TagReader(context)
        LibraryRepository(
            dao = DriveBeatDatabase.create(context).libraryDao(),
            mediaStore = MediaStoreScanner(context, id3),
            folders = FolderScanner(context, id3),
            permission = audioPermission,
        )
    }
    val localPlayback = LocalPlaybackController(context)

    /** True while DriveBeat itself is on screen; the floating bubble is hidden then. */
    val appVisible = MutableStateFlow(false)
}
