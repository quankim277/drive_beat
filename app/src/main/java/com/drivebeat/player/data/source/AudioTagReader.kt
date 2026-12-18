package com.drivebeat.player.data.source

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.drivebeat.player.core.format.cleanTag
import com.drivebeat.player.core.format.titleFromFileName
import com.drivebeat.player.data.database.TrackEntity
import com.drivebeat.player.data.database.TrackOrigin

/** Reads title, artist, album and duration of one file, fixing misread Vietnamese tags. */
class AudioTagReader(private val context: Context, private val id3: Id3TagReader) {
    /** Null when the file cannot be decoded as audio. */
    fun read(uri: Uri, name: String, size: Long, origin: TrackOrigin): TrackEntity? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            fun tag(key: Int) = cleanTag(retriever.extractMetadata(key))
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
            if (duration <= 0) return@runCatching null
            TrackEntity(
                mediaUri = uri.toString(),
                title = tag(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: titleFromFileName(name),
                artist = tag(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = tag(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                durationMs = duration,
                fileName = name,
                sizeBytes = size,
                origin = origin,
            ).let { id3.repair(it, stored = null) }
        } finally {
            retriever.release()
        }
    }.getOrNull()
}
