package com.drivebeat.player.data.source

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.drivebeat.player.core.format.cleanTag
import com.drivebeat.player.core.format.titleFromFileName
import com.drivebeat.player.data.database.TrackEntity
import com.drivebeat.player.data.database.TrackOrigin

/** Reads music indexed by Android on internal storage, SD and USB volumes. */
class MediaStoreScanner(private val context: Context, private val id3: Id3TagReader) {

    /** Returns null when the query fails, so a hiccup never marks the whole library as missing. */
    fun scan(known: Map<String, TrackEntity>): List<TrackEntity>? {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE,
        )
        val cursor = context.contentResolver.query(
            collection, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, null,
        ) ?: return null
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val fileName = c.getString(5).orEmpty()
                    val duration = c.getLong(4)
                    if (duration <= 0) continue
                    val track =
                        TrackEntity(
                            mediaUri = ContentUris.withAppendedId(collection, c.getLong(0)).toString(),
                            title = cleanTag(c.getString(1)) ?: titleFromFileName(fileName),
                            artist = cleanTag(c.getString(2)),
                            album = cleanTag(c.getString(3)),
                            durationMs = duration,
                            fileName = fileName,
                            sizeBytes = c.getLong(6),
                            origin = TrackOrigin.MEDIA_STORE,
                        )
                    add(id3.repair(track, known[track.mediaUri]))
                }
            }
        }
    }
}
