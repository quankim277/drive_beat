package com.drivebeat.player.domain.model

import com.drivebeat.player.core.format.searchKey

/** A song bookmarked while another app was playing it. */
data class SavedTrack(
    val id: Long,
    val title: String,
    val artist: String?,
    val sourceApp: String,
    val savedAt: Long,
    /** Local file the user linked, when it is available; null means still waiting for a source. */
    val linkedTrackId: Long?,
)

private val Spaces = Regex("\\s+")

/** Identifies a song regardless of letter case and stray spaces. Accents count: "Má" is not "Mạ". */
fun songKey(title: String, artist: String?): String =
    listOf(title, artist.orEmpty()).joinToString("\n") { it.trim().replace(Spaces, " ").lowercase() }

private val NotWord = Regex("[^\\p{L}\\p{N}]+")

private fun words(text: String): Set<String> = searchKey(text).split(NotWord).filterTo(HashSet()) { it.isNotEmpty() }

/**
 * Local files that look like [saved], best first. Video titles carry extra words ("Official MV"),
 * so what counts is how much of the file's own title appears in the saved one.
 */
fun suggestFiles(saved: SavedTrack, tracks: List<Track>): List<Track> {
    val wanted = words("${saved.title} ${saved.artist.orEmpty()}")
    fun share(text: String): Float = words(text).let { w -> if (w.isEmpty()) 0f else w.count { it in wanted }.toFloat() / w.size }
    return tracks
        .map { it to share(it.title) + share(it.artist.orEmpty()) / 2 }
        .filter { (track, score) -> score >= 0.75f && share(track.title) >= 0.6f }
        .sortedByDescending { it.second }
        .map { it.first }
}
