package com.drivebeat.player.domain.model

/** Domain models (DriveBeat.md §6). Saved tracks and downloads get persistence in phases 5 and 7. */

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

enum class ResolutionStatus { LINKED, AWAITING_SOURCE }

data class SavedTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val sourceApp: String,
    val savedAt: Long,
    val linkedTrackId: Long?,
    val resolutionStatus: ResolutionStatus,
)

enum class DownloadStatus { PENDING, DOWNLOADING, COMPLETED, FAILED }

data class Download(
    val id: Long,
    val title: String,
    val artist: String,
    val status: DownloadStatus,
    val progress: Float = 0f,
    val error: String? = null,
)

data class Playlist(val id: Long, val name: String, val trackCount: Int)

enum class PlaybackMode { SMART, OFFLINE_ONLY, EXTERNAL_CONTROL }

/** Distinguishes "no network" from "network without validated Internet". */
enum class Connectivity { ONLINE, NO_INTERNET, OFFLINE }

enum class RepeatMode { OFF, ALL, ONE }
