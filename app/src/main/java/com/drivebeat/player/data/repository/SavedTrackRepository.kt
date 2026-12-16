package com.drivebeat.player.data.repository

import com.drivebeat.player.data.database.SavedTrackDao
import com.drivebeat.player.data.database.SavedTrackEntity
import com.drivebeat.player.domain.model.SavedTrack
import com.drivebeat.player.domain.model.songKey
import com.drivebeat.player.playback.external.ExternalPlayback
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SavedTrackRepository(private val dao: SavedTrackDao) {
    /** Newest first. */
    val saved: Flow<List<SavedTrack>> = dao.observe().map { rows ->
        rows.map { (s, playableTrackId) -> SavedTrack(s.id, s.title, s.artist, s.sourceApp, s.savedAt, playableTrackId) }
    }

    /** [songKey] of every saved song. */
    val savedKeys: Flow<Set<String>> = saved.map { list -> list.mapTo(HashSet()) { songKey(it.title, it.artist) } }

    /** Saves what another app is playing, or removes it when it was saved already. */
    suspend fun toggle(playback: ExternalPlayback) {
        val key = songKey(playback.title, playback.artist)
        if (dao.deleteByKey(key) > 0) return
        dao.insert(
            SavedTrackEntity(
                songKey = key,
                title = playback.title,
                artist = playback.artist,
                album = playback.album,
                durationMs = playback.durationMs,
                sourcePackage = playback.packageName,
                sourceApp = playback.appName,
                sourceMediaId = playback.mediaId,
                sourceUrl = playback.mediaUrl,
                savedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun link(id: Long, trackId: Long?) = dao.link(id, trackId)
    suspend fun delete(id: Long) = dao.delete(id)
}
