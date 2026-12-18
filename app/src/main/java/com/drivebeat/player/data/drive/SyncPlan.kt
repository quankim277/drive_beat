package com.drivebeat.player.data.drive

/** One audio file in the synced Drive folder. [folderPath] is "" at the top, "Parent / Child" below. */
data class RemoteFile(
    val id: String,
    val name: String,
    val folderId: String,
    val folderPath: String,
    val md5: String?,
    val sizeBytes: Long,
)

data class SyncPlan(
    /** New files and files whose content changed on Drive, in folder then name order. */
    val download: List<RemoteFile>,
    /** Same content, but renamed or moved on Drive: only the stored row changes. */
    val moved: List<RemoteFile>,
    /** Downloaded files that are no longer in the Drive folder. */
    val delete: List<DriveFileEntity>,
    /** True when Drive listed nothing although files were synced before: nothing is deleted then. */
    val remoteLooksEmpty: Boolean,
) {
    val downloadBytes: Long get() = download.sumOf { it.sizeBytes }
}

/**
 * Compares the full Drive listing with what was downloaded. Only call it with a listing that was
 * read to the end: a partial one would delete files.
 */
fun planSync(remote: List<RemoteFile>, local: List<DriveFileEntity>): SyncPlan {
    val stored = local.associateBy { it.driveId }
    val download = mutableListOf<RemoteFile>()
    val moved = mutableListOf<RemoteFile>()
    for (file in remote) {
        val old = stored[file.id]
        when {
            old == null || contentChanged(old, file) -> download += file
            old.name != file.name || old.folderId != file.folderId || old.folderPath != file.folderPath -> moved += file
        }
    }
    val remoteIds = remote.mapTo(HashSet()) { it.id }
    val remoteLooksEmpty = remote.isEmpty() && local.isNotEmpty()
    val delete = if (remoteLooksEmpty) emptyList() else local.filter { it.driveId !in remoteIds }
    return SyncPlan(
        download = download.sortedWith(compareBy({ it.folderPath }, { it.name })),
        moved = moved,
        delete = delete,
        remoteLooksEmpty = remoteLooksEmpty,
    )
}

private fun contentChanged(old: DriveFileEntity, file: RemoteFile): Boolean =
    old.sizeBytes != file.sizeBytes ||
        (old.md5 != null && file.md5 != null && !old.md5.equals(file.md5, ignoreCase = true))

/** Extensions DriveBeat downloads; Drive often labels FLAC or M4A as a generic binary. */
private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "flac", "ogg", "oga", "opus", "wav")

fun isAudio(name: String, mimeType: String): Boolean =
    mimeType.startsWith("audio/") || name.substringAfterLast('.', "").lowercase() in AUDIO_EXTENSIONS

/** Local file name: the Drive id keeps it stable across renames; the extension helps the decoder. */
fun localFileName(file: RemoteFile): String {
    val ext = file.name.substringAfterLast('.', "").lowercase().filter { it.isLetterOrDigit() }.take(5)
    return if (ext.isEmpty()) file.id else "${file.id}.$ext"
}
