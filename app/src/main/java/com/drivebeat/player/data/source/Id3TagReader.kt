package com.drivebeat.player.data.source

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.Id3Decoder
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import com.drivebeat.player.core.format.cleanTag
import com.drivebeat.player.core.format.looksMisdecoded
import com.drivebeat.player.data.database.TrackEntity
import java.io.DataInputStream

/**
 * Android's own tag reader guesses a code page for short Vietnamese text and turns "Bùa Yêu" into
 * "Bůa Yęu" even when the file is correctly tagged. Doubtful tracks are re-read here, straight from
 * the ID3 tag.
 */
@OptIn(UnstableApi::class)
class Id3TagReader(private val context: Context) {

    /** [stored] is the row from the previous scan; an unchanged file is not opened again. */
    fun repair(track: TrackEntity, stored: TrackEntity?): TrackEntity {
        val doubtful = track.artist == null || listOfNotNull(track.title, track.artist, track.album).any(::looksMisdecoded)
        if (!doubtful) return track
        if (stored != null && stored.sizeBytes == track.sizeBytes) {
            return track.copy(title = stored.title, artist = stored.artist, album = stored.album)
        }
        val tags = runCatching { read(Uri.parse(track.mediaUri)) }.getOrNull() ?: return track
        return track.copy(
            title = cleanTag(tags["TIT2"]) ?: track.title,
            artist = cleanTag(tags["TPE1"]) ?: track.artist,
            album = cleanTag(tags["TALB"]) ?: track.album,
        )
    }

    private fun read(uri: Uri): Map<String, String>? {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        return DataInputStream(input.buffered()).use { stream ->
            val header = ByteArray(HEADER_SIZE).also(stream::readFully)
            if (String(header, 0, 3, Charsets.ISO_8859_1) != "ID3") return null
            // The tag size is stored as four 7-bit bytes.
            val size = (6..9).fold(0) { acc, i -> (acc shl 7) or (header[i].toInt() and 0x7F) }
            if (size > MAX_TAG_SIZE) return null
            val tag = header.copyOf(HEADER_SIZE + size)
            stream.readFully(tag, HEADER_SIZE, size)
            // Only text frames: skips copying the embedded cover.
            val metadata = Id3Decoder { _, id0, _, _, _ -> id0 == 'T'.code }.decode(tag, tag.size) ?: return null
            (0 until metadata.length()).map(metadata::get)
                .filterIsInstance<TextInformationFrame>()
                .associate { it.id to it.values.joinToString(", ") }
        }
    }

    private companion object {
        const val HEADER_SIZE = 10
        const val MAX_TAG_SIZE = 16 * 1024 * 1024
    }
}
