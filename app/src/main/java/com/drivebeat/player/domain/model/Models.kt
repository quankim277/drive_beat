package com.drivebeat.player.domain.model

/** Initial domain models (DriveBeat.md §6). Persistence comes in Phase 2. */

enum class SourceType { LOCAL, ONLINE, EXTERNAL }

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String?,
    val durationMs: Long,
    val artworkUri: String? = null,
    val localUri: String? = null,
    val sourceType: SourceType = SourceType.LOCAL,
    val sourceMediaId: String? = null,
    val sourceUrl: String? = null,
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

/** Origin of the current track: own library or a known external session. Reported, not chosen by the driver. */
enum class PlayerSource { LOCAL, YOUTUBE, ZING }

enum class RepeatMode { OFF, ALL, ONE }
