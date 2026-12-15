package com.drivebeat.player.service

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.drivebeat.player.DriveBeatApp
import com.drivebeat.player.MainActivity
import com.drivebeat.player.R
import com.drivebeat.player.domain.model.RepeatMode
import com.drivebeat.player.domain.model.StartPoint
import com.drivebeat.player.domain.model.Track
import com.drivebeat.player.domain.model.startPoint
import com.drivebeat.player.playback.local.toPlayerRepeatMode
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Sole owner of ExoPlayer. The UI only talks to it through a MediaController. Media3 keeps the
 * service in the foreground, with a media notification, while music plays.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as DriveBeatApp).container
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(SkipBrokenTracks(player))
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(SessionCallback())
            .build()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).setChannelName(R.string.nav_player).build()
                .apply { setSmallIcon(R.drawable.ic_notification) },
        )
        scope.launch { restore(player) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        scope.cancel()
        super.onDestroy()
    }

    /** Puts the last queue back, paused. Saving starts only afterwards, so an empty player never overwrites it. */
    private suspend fun restore(player: Player) {
        val last = runCatching { loadLastQueue() }.getOrNull()
        if (last != null) {
            // A media key or autoplay may already have filled the queue through onPlaybackResumption.
            if (player.mediaItemCount == 0) player.setMediaItems(last.items, last.start.index, last.start.positionMs)
            player.shuffleModeEnabled = last.shuffle
            player.repeatMode = last.repeat.toPlayerRepeatMode()
        }
        SnapshotSaver(player, container.snapshots, scope).start()
    }

    private class LastQueue(val items: List<MediaItem>, val start: StartPoint, val shuffle: Boolean, val repeat: RepeatMode)

    private suspend fun loadLastQueue(): LastQueue? {
        val snapshot = container.snapshots.load() ?: return null
        val tracks = container.library.resolve(snapshot.trackIds)
        if (tracks.isEmpty()) return null
        return LastQueue(tracks.map { it.toMediaItem() }, snapshot.startPoint(tracks.map { it.id }), snapshot.shuffle, snapshot.repeat)
    }

    /**
     * Controllers only send library ids; the file uri is always looked up here, so another app
     * connected to the session cannot make DriveBeat open arbitrary uris.
     */
    private inner class SessionCallback : MediaSession.Callback {
        /** Play was pressed with nothing queued (hardware key, autoplay, app): last queue, else the whole library. */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = future {
            loadLastQueue()?.let { MediaSession.MediaItemsWithStartPosition(it.items, it.start.index, it.start.positionMs) }
                ?: MediaSession.MediaItemsWithStartPosition(container.library.tracks.first().map { it.toMediaItem() }, 0, 0)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = future {
            container.library.resolve(mediaItems.mapNotNull { it.mediaId.toLongOrNull() }).map { it.toMediaItem() }.toMutableList()
        }

        private fun <T> future(block: suspend () -> T): ListenableFuture<T> {
            val future = SettableFuture.create<T>()
            scope.launch { runCatching { block() }.onSuccess(future::set).onFailure(future::setException) }
            return future
        }
    }

    /** Skips unreadable files, but stops once every queued item failed in a row. */
    private class SkipBrokenTracks(private val player: Player) : Player.Listener {
        private var failures = 0

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) failures = 0
        }

        override fun onPlayerError(error: PlaybackException) {
            failures++
            if (failures < player.mediaItemCount && player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.prepare()
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun Track.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(Uri.parse(localUri))
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setDurationMs(durationMs)
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .build(),
    )
    .build()
