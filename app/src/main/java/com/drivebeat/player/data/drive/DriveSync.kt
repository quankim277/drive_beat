package com.drivebeat.player.data.drive

import android.content.Context
import android.net.Uri
import android.os.StatFs
import com.drivebeat.player.data.database.TrackOrigin
import com.drivebeat.player.data.source.AudioTagReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

data class SyncResult(
    val finishedAtMs: Long,
    val downloaded: Int,
    val moved: Int,
    val deleted: Int,
    val failed: Int,
    /** Why the run stopped early, or a warning such as [DriveError.REMOTE_EMPTY]; null when all went well. */
    val error: DriveError?,
    /** Bytes still to download, e.g. waiting for confirmation or after losing the network. */
    val pendingBytes: Long = 0,
)

data class SyncStatus(
    val running: Boolean = false,
    val doneFiles: Int = 0,
    val totalFiles: Int = 0,
    val doneBytes: Long = 0,
    val totalBytes: Long = 0,
    val last: SyncResult? = null,
)

/**
 * One-way copy of the chosen Drive folder into app storage. A file only counts as synced once it
 * is complete, matches Drive's MD5 and decodes as audio; anything else stays a `.part` file.
 */
class DriveSync(
    context: Context,
    private val config: DriveConfig,
    private val dao: DriveFileDao,
    private val tags: AudioTagReader,
    private val scope: CoroutineScope,
    /** True for a file that is playing now: it is not deleted until a later run. */
    private val isInUse: suspend (File) -> Boolean = { false },
    /** Called after a run that changed the downloaded files, e.g. to refresh the library. */
    private val onChanged: suspend () -> Unit = {},
) {
    val dir = driveDir(context)
    private val lock = Mutex()
    private var job: Job? = null
    private val _status = MutableStateFlow(SyncStatus())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    init {
        scope.launch { config.lastResult()?.let { last -> _status.update { if (it.last == null) it.copy(last = last) else it } } }
    }

    /**
     * Starts a run unless one is going; returns false when one already was. Without [confirmLarge]
     * a run that has more than [LARGE_SYNC_BYTES] to download stops with [DriveError.NEEDS_CONFIRM].
     */
    @Synchronized
    fun start(confirmLarge: Boolean = false): Boolean {
        if (job?.isActive == true) return false
        job = scope.launch { run(confirmLarge) }
        return true
    }

    @Synchronized
    fun stop() {
        job?.cancel()
    }

    /** After choosing another folder: the last result was about the old one. */
    fun forgetLast() = _status.update { it.copy(last = null) }

    fun localFile(row: DriveFileEntity) = File(dir, row.localName)

    suspend fun run(confirmLarge: Boolean = false): SyncResult = lock.withLock {
        withContext(Dispatchers.IO) {
            _status.update { it.copy(running = true, doneFiles = 0, totalFiles = 0, doneBytes = 0, totalBytes = 0) }
            config.markRunning(System.currentTimeMillis())
            val counts = Counts()
            val result = try {
                try {
                    sync(counts, confirmLarge)
                } finally {
                    if (counts.changed) withContext(NonCancellable) { onChanged() }
                }
                counts.result(if (counts.remoteEmpty) DriveError.REMOTE_EMPTY else null)
            } catch (e: CancellationException) {
                _status.update { it.copy(running = false) }
                withContext(NonCancellable) { config.clearRunning() }
                throw e
            } catch (e: DriveException) {
                counts.result(e.error)
            } catch (e: Exception) {
                // e.g. a malformed reply: report it rather than leave the run looking busy.
                counts.result(DriveError.HTTP)
            }
            _status.update { it.copy(running = false, last = result) }
            config.saveResult(result)
            result
        }
    }

    /** Deletes every downloaded file and its record, e.g. after disconnecting Drive. */
    suspend fun removeAll() = lock.withLock {
        withContext(Dispatchers.IO) {
            for (row in dao.all()) {
                localFile(row).delete()
                dao.delete(row.driveId)
            }
            dir.listFiles()?.forEach { it.delete() }
            onChanged()
        }
    }

    private suspend fun sync(counts: Counts, confirmLarge: Boolean) {
        val key = config.loadKey() ?: throw DriveException(DriveError.NOT_SET_UP)
        val folder = config.currentFolder() ?: throw DriveException(DriveError.NOT_SET_UP)
        dir.mkdirs()
        val client = DriveClient(key)
        // Also catches a folder that was deleted or unshared, and keeps its name current.
        val current = client.folder(folder.id)
        if (current.name != folder.name) config.setFolder(current)
        val remote = client.listAudio(folder.id)
        // A record without its file (restored backup, file removed by hand) must be downloaded again.
        val (present, missing) = dao.all().partition { localFile(it).isFile }
        missing.forEach { dao.delete(it.driveId) }
        if (missing.isNotEmpty()) counts.changed = true
        val plan = planSync(remote, present)
        counts.remoteEmpty = plan.remoteLooksEmpty

        val stored = present.associateBy { it.driveId }
        for (file in plan.moved) {
            val old = stored[file.id] ?: continue
            dao.upsert(old.copy(name = file.name, folderId = file.folderId, folderPath = file.folderPath))
            counts.moved++
        }
        for (row in plan.delete) {
            val f = localFile(row)
            if (isInUse(f)) continue
            f.delete()
            dao.delete(row.driveId)
            counts.deleted++
        }
        // Partial downloads of files that left the folder would never be finished.
        val wanted = plan.download.mapTo(HashSet()) { partName(it) }
        dir.listFiles { f -> f.name.endsWith(PART) && f.name !in wanted }?.forEach { it.delete() }

        counts.pendingBytes = plan.downloadBytes
        if (plan.downloadBytes > LARGE_SYNC_BYTES && !confirmLarge) throw DriveException(DriveError.NEEDS_CONFIRM)
        _status.update { it.copy(totalFiles = plan.download.size, totalBytes = plan.downloadBytes) }
        var doneBytes = 0L
        for (file in plan.download) {
            try {
                fetch(client, file, doneBytes, stored[file.id])
                counts.downloaded++
                counts.pendingBytes -= file.sizeBytes
            } catch (e: DriveException) {
                // Without network or space the other files would fail the same way.
                if (e.error == DriveError.NETWORK || e.error == DriveError.NO_SPACE) throw e
                counts.failed++
            }
            doneBytes += file.sizeBytes
            _status.update { it.copy(doneFiles = it.doneFiles + 1, doneBytes = doneBytes) }
        }
    }

    private suspend fun fetch(client: DriveClient, file: RemoteFile, before: Long, previous: DriveFileEntity?) {
        val part = File(dir, partName(file))
        val needed = file.sizeBytes - part.length().coerceAtMost(file.sizeBytes)
        if (StatFs(dir.path).availableBytes - needed < FREE_SPACE_RESERVE) throw DriveException(DriveError.NO_SPACE)

        var reported = 0L
        client.download(file, part) { bytes ->
            if (bytes - reported >= PROGRESS_STEP) {
                reported = bytes
                _status.update { it.copy(doneBytes = before + bytes) }
            }
        }
        val valid = part.length() == file.sizeBytes && (file.md5 == null || md5(part).equals(file.md5, ignoreCase = true))
        val track = if (valid) tags.read(Uri.fromFile(part), file.name, file.sizeBytes, TrackOrigin.DRIVE) else null
        if (track == null) {
            part.delete()
            throw DriveException(DriveError.BAD_FILE)
        }
        val target = File(dir, localFileName(file))
        // Renaming over a playing file is safe: the player keeps reading the old one.
        if (!part.renameTo(target)) throw DriveException(DriveError.BAD_FILE)
        dao.upsert(
            DriveFileEntity(
                driveId = file.id, name = file.name, folderId = file.folderId, folderPath = file.folderPath,
                md5 = file.md5, sizeBytes = file.sizeBytes, localName = target.name,
                title = track.title, artist = track.artist, album = track.album, durationMs = track.durationMs,
            ),
        )
        // New content can come with a new extension: drop the old copy, unless it is playing.
        previous?.let(::localFile)?.takeIf { it != target && !isInUse(it) }?.delete()
    }

    private fun partName(file: RemoteFile) = file.id + PART

    private fun md5(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private class Counts {
        var downloaded = 0
        var moved = 0
        var deleted = 0
        var failed = 0
        var remoteEmpty = false
        var pendingBytes = 0L
        var changed = false
            get() = field || downloaded + moved + deleted > 0
        fun result(error: DriveError?) =
            SyncResult(System.currentTimeMillis(), downloaded, moved, deleted, failed, error, pendingBytes.coerceAtLeast(0))
    }

    private companion object {
        const val PART = ".part"
        const val FREE_SPACE_RESERVE = 1L shl 30
        const val PROGRESS_STEP = 256L * 1024
    }
}

/** Where synced music is stored; excluded from Android backup by the backup rules in res/xml. */
fun driveDir(context: Context) = File(context.filesDir, "drive")
