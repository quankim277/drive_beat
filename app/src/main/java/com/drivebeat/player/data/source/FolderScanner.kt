package com.drivebeat.player.data.source

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.drivebeat.player.core.format.cleanTag
import com.drivebeat.player.core.format.titleFromFileName
import com.drivebeat.player.data.database.TrackEntity
import com.drivebeat.player.data.database.TrackOrigin

/** Reads folders the user picked through the Storage Access Framework. */
class FolderScanner(private val context: Context, private val id3: Id3TagReader) {
    private val resolver get() = context.contentResolver

    fun persist(tree: Uri) = resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)

    /**
     * Scans every granted folder. [known] holds already stored rows by uri so unchanged files are
     * not opened again. [isDuplicate] skips files MediaStore already provides.
     */
    fun scanAll(known: Map<String, TrackEntity>, isDuplicate: (String, Long) -> Boolean): List<TrackEntity> =
        resolver.persistedUriPermissions.filter { it.isReadPermission }.flatMap { permission ->
            // An unplugged drive throws; its tracks then simply become unavailable.
            runCatching { scanTree(permission.uri, known, isDuplicate) }.getOrDefault(emptyList())
        }

    private fun scanTree(
        tree: Uri,
        known: Map<String, TrackEntity>,
        isDuplicate: (String, Long) -> Boolean,
    ): List<TrackEntity> {
        val result = mutableListOf<TrackEntity>()
        val pending = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(tree)))
        val projection = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE)
        while (pending.isNotEmpty()) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, pending.removeFirst())
            resolver.query(children, projection, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val docId = c.getString(0)
                    val name = c.getString(1).orEmpty()
                    val mime = c.getString(2).orEmpty()
                    val size = c.getLong(3)
                    if (mime == Document.MIME_TYPE_DIR) {
                        pending += docId
                    } else if (mime.startsWith("audio/") && !isDuplicate(name, size)) {
                        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, docId)
                        val old = known[uri.toString()]?.takeIf { it.sizeBytes == size }
                        (old ?: read(uri, name, size))?.let(result::add)
                    }
                }
            }
        }
        return result
    }

    /** Null when the file cannot be decoded as audio. */
    private fun read(uri: Uri, name: String, size: Long): TrackEntity? = runCatching {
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
                origin = TrackOrigin.FOLDER,
            ).let { id3.repair(it, stored = null) }
        } finally {
            retriever.release()
        }
    }.getOrNull()
}
