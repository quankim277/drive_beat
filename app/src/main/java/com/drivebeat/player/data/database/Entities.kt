package com.drivebeat.player.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TrackOrigin { MEDIA_STORE, FOLDER, DRIVE }

/**
 * One playable local file. Rows are never deleted when a file disappears (USB unplugged, SD removed):
 * [available] turns false so favourites and playlists survive until it comes back.
 */
@Entity(tableName = "track", indices = [Index("mediaUri", unique = true)])
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaUri: String,
    val title: String,
    /** Null when the file has no readable artist tag. */
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    val fileName: String,
    val sizeBytes: Long,
    val origin: TrackOrigin,
    val available: Boolean = true,
    val favorite: Boolean = false,
)

@Entity(tableName = "playlist", indices = [Index("driveFolderId", unique = true)])
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Set for a playlist mirrored from a Drive folder: the sync owns it and it is read-only here. */
    val driveFolderId: String? = null,
)

@Entity(
    tableName = "playlist_track",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(PlaylistEntity::class, ["id"], ["playlistId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(TrackEntity::class, ["id"], ["trackId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("trackId")],
)
data class PlaylistTrackEntity(val playlistId: Long, val trackId: Long, val position: Int)

data class PlaylistWithCount(val id: Long, val name: String, val trackCount: Int, val driveFolderId: String?)
