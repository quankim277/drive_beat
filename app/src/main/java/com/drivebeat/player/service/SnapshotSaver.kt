package com.drivebeat.player.service

import androidx.media3.common.C
import androidx.media3.common.Player
import com.drivebeat.player.data.repository.PlaybackSnapshotStore
import com.drivebeat.player.playback.local.toRepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps the stored snapshot close to what is playing. The box can lose power at any moment, so the
 * position is written every [SAVE_INTERVAL_MS] while playing as well as on every pause, seek or
 * track change.
 */
internal class SnapshotSaver(
    private val player: Player,
    private val store: PlaybackSnapshotStore,
    private val scope: CoroutineScope,
) : Player.Listener {
    private var ticker: Job? = null

    /** Also covers a queue that was filled, or started, before the listener was attached. */
    fun start() {
        player.addListener(this)
        if (player.mediaItemCount > 0) {
            saveQueue()
            savePosition()
        }
        updateTicker()
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.containsAny(
                Player.EVENT_TIMELINE_CHANGED, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED, Player.EVENT_REPEAT_MODE_CHANGED,
            )
        ) {
            saveQueue()
        }
        if (events.containsAny(
                Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_POSITION_DISCONTINUITY, Player.EVENT_IS_PLAYING_CHANGED,
            )
        ) {
            savePosition()
        }
        if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) updateTicker()
    }

    private fun updateTicker() {
        ticker?.cancel()
        ticker = if (!player.isPlaying) null else scope.launch {
            while (isActive) {
                delay(SAVE_INTERVAL_MS)
                savePosition()
            }
        }
    }

    private fun saveQueue() {
        val ids = List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId.toLongOrNull() ?: 0 }
        val shuffle = player.shuffleModeEnabled
        val repeat = player.repeatMode.toRepeatMode()
        scope.launch { store.saveQueue(ids, shuffle, repeat) }
    }

    private fun savePosition() {
        // A finished queue starts over from its first track next time.
        val ended = player.playbackState == Player.STATE_ENDED
        val first = if (ended) player.currentTimeline.getFirstWindowIndex(player.shuffleModeEnabled) else C.INDEX_UNSET
        val index = if (first != C.INDEX_UNSET) first else player.currentMediaItemIndex
        if (index !in 0 until player.mediaItemCount) return
        val trackId = player.getMediaItemAt(index).mediaId.toLongOrNull() ?: return
        val position = if (ended) 0 else player.currentPosition
        scope.launch { store.savePosition(trackId, index, position) }
    }

    private companion object {
        const val SAVE_INTERVAL_MS = 5_000L
    }
}
