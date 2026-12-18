package com.drivebeat.player.domain.model

/** Domain models (DriveBeat.md §6). Downloads get persistence in phase 7. */

/** Size of the floating bubble; the opened mini player is the same for both. */
enum class BubbleSize { SMALL, LARGE }

enum class SourceType { LOCAL, ONLINE, EXTERNAL }

data class Track(
    val id: Long,
    val title: String,
    /** Null when the file has no readable artist tag. */
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    val artworkUri: String? = null,
    val localUri: String? = null,
    val sourceType: SourceType = SourceType.LOCAL,
    val sourceMediaId: String? = null,
    val sourceUrl: String? = null,
    val isFavorite: Boolean = false,
) {
    val isOfflineReady: Boolean get() = localUri != null
}

enum class DownloadStatus { PENDING, DOWNLOADING, COMPLETED, FAILED }

data class Download(
    val id: Long,
    val title: String,
    val artist: String,
    val status: DownloadStatus,
    val progress: Float = 0f,
    val error: String? = null,
)

/** [fromDrive]: mirrors a Google Drive folder; the sync keeps it up to date, so it is not edited in the app. */
data class Playlist(val id: Long, val name: String, val trackCount: Int, val fromDrive: Boolean = false)

enum class PlaybackMode { SMART, OFFLINE_ONLY, EXTERNAL_CONTROL }

/** Distinguishes "no network" from "network without validated Internet". */
enum class Connectivity { ONLINE, NO_INTERNET, OFFLINE }

enum class RepeatMode { OFF, ALL, ONE }
