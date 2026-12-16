package com.drivebeat.player.playback.local

import android.content.ComponentName
import android.content.Context
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.drivebeat.player.domain.model.RepeatMode
import com.drivebeat.player.service.PlaybackService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class QueueItem(val trackId: Long, val title: String, val artist: String?)

data class LocalPlaybackState(
    val queue: List<QueueItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0,
    val hasNext: Boolean = false,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
) {
    val current: QueueItem? get() = queue.getOrNull(currentIndex)
}

/** Client side of [PlaybackService]. Call from the main thread only. */
@OptIn(UnstableApi::class)
class LocalPlaybackController(private val context: Context) {
    private var future: ListenableFuture<MediaController>? = null
    private val controller: MediaController? get() = future?.takeIf { it.isDone && !it.isCancelled }?.let { runCatching { it.get() }.getOrNull() }

    private val _state = MutableStateFlow(LocalPlaybackState())
    val state: StateFlow<LocalPlaybackState> = _state.asStateFlow()

    private val _failedTracks = MutableSharedFlow<String>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    /** Titles of tracks that could not be played. */
    val failedTracks: SharedFlow<String> = _failedTracks.asSharedFlow()

    val positionMs: Long get() = controller?.currentPosition?.coerceAtLeast(0) ?: 0

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val rebuildQueue = events.contains(Player.EVENT_TIMELINE_CHANGED)
            publish(player, rebuildQueue)
        }

        override fun onPlayerError(error: PlaybackException) {
            controller?.mediaMetadata?.title?.let { _failedTracks.tryEmit(it.toString()) }
        }
    }

    /** Binds to the service while the UI is visible. */
    fun connect() = withController { }

    fun release() {
        future?.let(MediaController::releaseFuture)
        future = null
    }

    fun play(trackIds: List<Long>, startIndex: Int) = withController { c ->
        c.setMediaItems(trackIds.map { MediaItem.Builder().setMediaId(it.toString()).build() }, startIndex, 0)
        c.prepare()
        c.play()
    }

    /** Continues the current queue; with an empty one the service brings back the last queue or the library. */
    fun resume() = withController {
        rewindFinishedQueue(it)
        it.play()
    }

    /** Also restarts a finished queue and retries after an error. */
    fun togglePlay() = withController {
        // Rewinding makes a finished player count as playing again, so toggling after it would pause.
        if (it.playbackState == Player.STATE_ENDED) {
            rewindFinishedQueue(it)
            it.play()
        } else {
            Util.handlePlayPauseButtonAction(it)
        }
    }

    /** Once the whole queue has played, start over from its first track; Media3 alone would only repeat the last one. */
    private fun rewindFinishedQueue(player: Player) {
        if (player.playbackState != Player.STATE_ENDED) return
        val first = player.currentTimeline.getFirstWindowIndex(player.shuffleModeEnabled)
        if (first != C.INDEX_UNSET) player.seekToDefaultPosition(first)
    }

    fun next() = withController { it.seekToNext() }
    /** Restarts the track first when it is more than a few seconds in. */
    fun previous() = withController { it.seekToPrevious() }
    fun seekTo(ms: Long) = withController { it.seekTo(ms) }
    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun playQueueItem(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) {
            it.seekToDefaultPosition(index)
            it.prepare()
            it.play()
        }
    }

    fun removeQueueItem(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) it.removeMediaItem(index)
    }

    private fun withController(block: (MediaController) -> Unit) {
        controller?.takeIf { it.isConnected }?.let { return block(it) }
        val pending = future?.takeIf { !it.isDone } ?: run {
            release()
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            MediaController.Builder(context, token).buildAsync().also { created ->
                future = created
                created.addListener({
                    runCatching { created.get() }.getOrNull()?.let {
                        it.addListener(listener)
                        publish(it, rebuildQueue = true)
                    }
                }, ContextCompat.getMainExecutor(context))
            }
        }
        pending.addListener({ runCatching { pending.get() }.getOrNull()?.let(block) }, ContextCompat.getMainExecutor(context))
    }

    private fun publish(player: Player, rebuildQueue: Boolean) {
        val old = _state.value
        val queue = if (rebuildQueue) {
            List(player.mediaItemCount) { i ->
                val item = player.getMediaItemAt(i)
                QueueItem(
                    trackId = item.mediaId.toLongOrNull() ?: 0,
                    title = item.mediaMetadata.title?.toString().orEmpty(),
                    artist = item.mediaMetadata.artist?.toString(),
                )
            }
        } else {
            old.queue
        }
        _state.value = LocalPlaybackState(
            queue = queue,
            currentIndex = if (queue.isEmpty()) -1 else player.currentMediaItemIndex,
            isPlaying = !Util.shouldShowPlayButton(player),
            durationMs = player.duration.takeIf { it != C.TIME_UNSET }
                ?: player.mediaMetadata.durationMs ?: 0,
            hasNext = player.hasNextMediaItem(),
            shuffle = player.shuffleModeEnabled,
            repeat = player.repeatMode.toRepeatMode(),
        )
    }
}

fun @receiver:Player.RepeatMode Int.toRepeatMode(): RepeatMode = when (this) {
    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
    else -> RepeatMode.OFF
}

@Player.RepeatMode
fun RepeatMode.toPlayerRepeatMode(): Int = when (this) {
    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    RepeatMode.OFF -> Player.REPEAT_MODE_OFF
}
