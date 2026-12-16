package com.drivebeat.player.playback.external

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.drivebeat.player.data.repository.LastHeardStore
import com.drivebeat.player.data.repository.LibraryRepository
import com.drivebeat.player.data.repository.SavedTrackRepository
import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.domain.model.songKey
import com.drivebeat.player.playback.local.LocalPlaybackController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

/**
 * Remembers the last song of another app and, after the next start, offers to go on with it.
 * The offer shows up once per process and goes away by itself; nothing is ever opened without a tap.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ResumeController(
    private val context: Context,
    private val store: LastHeardStore,
    private val external: ExternalSessionController,
    private val local: LocalPlaybackController,
    private val library: LibraryRepository,
    savedTracks: SavedTrackRepository,
    connectivity: Flow<Connectivity>,
    mode: Flow<PlaybackMode>,
    private val scope: CoroutineScope,
) {
    private val _offer = MutableStateFlow<ResumeOffer?>(null)
    val offer: StateFlow<ResumeOffer?> = _offer.asStateFlow()
    private val over = MutableStateFlow(false)

    /** Phone hotspots can drop several times right after connecting. */
    private val stableOnline = connectivity.map { it == Connectivity.ONLINE }.distinctUntilChanged().transformLatest {
        if (it) delay(STABLE_MS)
        emit(it)
    }.onStart { emit(false) }.distinctUntilChanged()

    private val otherAppSeen = external.sessions.map { it.isNotEmpty() }.runningFold(false) { seen, now -> seen || now }.distinctUntilChanged()

    init {
        scope.launch {
            // Read before recording starts, or the new song would replace the one to offer.
            val last = store.load()
            launch { record() }
            val key = last?.let { songKey(it.title, it.artist) }
            val linked = savedTracks.saved.map { list -> list.find { songKey(it.title, it.artist) == key }?.linkedTrackId }.distinctUntilChanged()
            launch {
                offer.first { it != null }
                delay(OFFER_MS)
                over.value = true
            }
            combine(
                combine(linked, mode, stableOnline, otherAppSeen) { track, m, online, seen -> resumeOffer(last, track, m, online, seen) },
                over,
            ) { offer, isOver -> offer to isOver }
                .takeWhile { (_, isOver) -> !isOver }
                .collect { (offer, _) -> _offer.value = offer }
            _offer.value = null
        }
    }

    /** Waits a moment per song: apps send the artist late, and skipping through songs should not write each one. */
    private suspend fun record() = external.sessions
        .map { list -> list.find { it.isPlaying }?.let { LastHeard(it.packageName, it.appName, it.title, it.artist) } }
        .distinctUntilChanged()
        .collectLatest { song ->
            if (song == null) return@collectLatest
            delay(RECORD_AFTER_MS)
            store.save(song)
        }

    /** Plays the linked file, or opens the app: YouTube at a search for the song, any other at its start screen. */
    fun accept() {
        val offer = offer.value ?: return
        if (offer.linkedTrackId != null) {
            over.value = true
            scope.launch {
                val ids = library.tracks.first().map { it.id }
                val index = ids.indexOf(offer.linkedTrackId)
                if (index >= 0) local.play(ids, index)
            }
        } else if (!openSearch(offer.song)) {
            external.openApp(offer.song.packageName)
        }
    }

    private fun openSearch(song: LastHeard): Boolean {
        val url = Uri.parse("https://www.youtube.com/results").buildUpon()
            .appendQueryParameter("search_query", listOfNotNull(song.title, song.artist).joinToString(" ")).build()
        val intent = Intent(Intent.ACTION_VIEW, url).setPackage(song.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Fails for every app that does not handle YouTube links.
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    private companion object {
        const val STABLE_MS = 8_000L
        const val RECORD_AFTER_MS = 5_000L
        const val OFFER_MS = 5 * 60_000L
    }
}
