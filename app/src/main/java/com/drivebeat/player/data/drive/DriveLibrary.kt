package com.drivebeat.player.data.drive

import com.drivebeat.player.core.format.NaturalOrder
import com.drivebeat.player.data.database.TrackEntity
import com.drivebeat.player.data.database.TrackOrigin

/** A Drive sub-folder shown as a playlist; [trackIds] are library track ids in file-name order. */
data class FolderPlaylist(val driveFolderId: String, val name: String, val trackIds: List<Long>)

/** What the library should hold for the downloaded Drive files. */
data class DriveLibrary(
    /** Rows for [TrackOrigin.DRIVE]; files already in the library from elsewhere are left out. */
    val tracks: List<TrackEntity>,
    /** Builds the playlists once [tracks] were stored; [trackIdOf] maps a library uri to its id. */
    val playlists: (trackIdOf: (DriveFileEntity) -> Long?) -> List<FolderPlaylist>,
)

/**
 * [uriOf] gives the playable uri of a downloaded file. [existing] maps (file name, size) to the
 * id of an available track from another source: that copy is reused, which keeps its favourite.
 */
fun driveLibrary(
    files: List<DriveFileEntity>,
    uriOf: (DriveFileEntity) -> String,
    existing: Map<Pair<String, Long>, Long>,
): DriveLibrary {
    val own = files.filter { (it.name to it.sizeBytes) !in existing }
    val tracks = own.map {
        TrackEntity(
            mediaUri = uriOf(it), title = it.title, artist = it.artist, album = it.album,
            durationMs = it.durationMs, fileName = it.name, sizeBytes = it.sizeBytes, origin = TrackOrigin.DRIVE,
        )
    }
    return DriveLibrary(tracks) { trackIdOf ->
        files.filter { it.folderPath.isNotEmpty() }
            .groupBy { it.folderId }
            .map { (folderId, inFolder) ->
                val sorted = inFolder.sortedWith(compareBy(NaturalOrder) { it.name })
                FolderPlaylist(
                    driveFolderId = folderId,
                    name = inFolder.first().folderPath,
                    // Two identical copies in one folder share a track: list it once.
                    trackIds = sorted.mapNotNull { existing[it.name to it.sizeBytes] ?: trackIdOf(it) }.distinct(),
                )
            }
            .filter { it.trackIds.isNotEmpty() }
    }
}
