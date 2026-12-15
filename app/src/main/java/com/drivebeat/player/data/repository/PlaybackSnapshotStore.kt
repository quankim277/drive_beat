package com.drivebeat.player.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.drivebeat.player.domain.model.PlaybackSnapshot
import com.drivebeat.player.domain.model.RepeatMode
import kotlinx.coroutines.flow.first

private val Context.queueStore by preferencesDataStore("playback_queue")
private val Context.positionStore by preferencesDataStore("playback_position")

/**
 * Two files: the position is rewritten every few seconds and must stay tiny, while the queue can
 * hold thousands of ids and rarely changes. DataStore replaces files atomically, so cutting the
 * power mid-write leaves the previous version intact.
 */
class PlaybackSnapshotStore(private val context: Context) {

    suspend fun saveQueue(trackIds: List<Long>, shuffle: Boolean, repeat: RepeatMode) {
        context.queueStore.edit {
            it[IDS] = trackIds.joinToString(",")
            it[SHUFFLE] = shuffle
            it[REPEAT] = repeat.name
        }
    }

    suspend fun savePosition(trackId: Long, index: Int, positionMs: Long) {
        context.positionStore.edit {
            it[TRACK] = trackId
            it[INDEX] = index
            it[POSITION] = positionMs
        }
    }

    /** Null when nothing was playing. */
    suspend fun load(): PlaybackSnapshot? {
        val queue = context.queueStore.data.first()
        val position = context.positionStore.data.first()
        val ids = queue[IDS].orEmpty().split(',').mapNotNull(String::toLongOrNull)
        if (ids.isEmpty()) return null
        return PlaybackSnapshot(
            trackIds = ids,
            currentTrackId = position[TRACK] ?: ids.first(),
            index = position[INDEX] ?: 0,
            positionMs = position[POSITION] ?: 0,
            shuffle = queue[SHUFFLE] ?: false,
            repeat = RepeatMode.entries.find { it.name == queue[REPEAT] } ?: RepeatMode.OFF,
        )
    }

    private companion object {
        val IDS = stringPreferencesKey("ids")
        val SHUFFLE = booleanPreferencesKey("shuffle")
        val REPEAT = stringPreferencesKey("repeat")
        val TRACK = longPreferencesKey("track")
        val INDEX = intPreferencesKey("index")
        val POSITION = longPreferencesKey("position_ms")
    }
}
