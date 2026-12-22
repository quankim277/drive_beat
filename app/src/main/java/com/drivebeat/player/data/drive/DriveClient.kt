package com.drivebeat.player.data.drive

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.PrivateKey

/** The parts of a service-account JSON key that are used. */
class ServiceAccountKey(val clientEmail: String, val privateKey: PrivateKey, val tokenUri: String) {
    companion object {
        /** Throws [DriveException] with [DriveError.BAD_KEY] when [json] is not a service-account key. */
        fun parse(json: String): ServiceAccountKey = try {
            val o = JSONObject(json)
            require(o.optString("type") == "service_account")
            ServiceAccountKey(
                clientEmail = o.getString("client_email"),
                privateKey = privateKeyFromPem(o.getString("private_key")),
                tokenUri = o.optString("token_uri").ifEmpty { DEFAULT_TOKEN_URI },
            )
        } catch (e: Exception) {
            throw DriveException(DriveError.BAD_KEY, cause = e)
        }

        private const val DEFAULT_TOKEN_URI = "https://oauth2.googleapis.com/token"
    }
}

enum class DriveError {
    NOT_SET_UP, BAD_KEY, AUTH, FOLDER_GONE, NETWORK, HTTP, NO_SPACE, BAD_FILE, REMOTE_EMPTY,
    /** More than [LARGE_SYNC_BYTES] to download: waits for the user to confirm. */
    NEEDS_CONFIRM,
    /** The process died during a run (power cut, reboot): found at the next start. */
    INTERRUPTED,
}

/** A sync that would download more than this asks first: it may run over mobile data. */
const val LARGE_SYNC_BYTES = 500L * 1024 * 1024

class DriveException(val error: DriveError, val httpCode: Int = 0, cause: Throwable? = null) :
    IOException("$error${if (httpCode != 0) " ($httpCode)" else ""}", cause)

data class DriveFolder(val id: String, val name: String)

/**
 * Read-only Google Drive v3 access with a service account. Blocking: call from Dispatchers.IO.
 * Nothing here logs the key, tokens or file names.
 */
class DriveClient(private val key: ServiceAccountKey) {
    private var token: String? = null
    private var tokenExpiresAtMs = 0L
    /** Server time minus box time; the box clock can be wrong right after power-on. */
    @Volatile private var clockOffsetMs = 0L

    /** Folders someone shared with the service account. */
    fun sharedFolders(): List<DriveFolder> =
        query("sharedWithMe = true and mimeType = '$FOLDER_MIME' and trashed = false", "files(id,name)")
            .map { DriveFolder(it.getString("id"), it.getString("name")) }
            .sortedBy { it.name.lowercase() }

    fun folder(id: String): DriveFolder {
        val o = getJson("$API/files/${enc(id)}?fields=id,name,mimeType,trashed&supportsAllDrives=true")
        if (o.optString("mimeType") != FOLDER_MIME || o.optBoolean("trashed")) throw DriveException(DriveError.FOLDER_GONE)
        return DriveFolder(o.getString("id"), o.getString("name"))
    }

    /** Every audio file below [root], read to the last page; throws rather than return a partial list. */
    fun listAudio(root: String): List<RemoteFile> {
        val result = mutableListOf<RemoteFile>()
        val seen = hashSetOf(root)
        val pending = ArrayDeque(listOf(root to ""))
        while (pending.isNotEmpty()) {
            val (folderId, path) = pending.removeFirst()
            val children = query(
                "'$folderId' in parents and trashed = false",
                "files(id,name,mimeType,md5Checksum,size)",
            )
            for (c in children) {
                val id = c.getString("id")
                val name = c.getString("name")
                val mime = c.optString("mimeType")
                if (mime == FOLDER_MIME) {
                    if (seen.add(id)) pending += id to (if (path.isEmpty()) name else "$path / $name")
                } else if (isAudio(name, mime) && c.has("size")) {
                    result += RemoteFile(
                        id = id, name = name, folderId = folderId, folderPath = path,
                        md5 = c.optString("md5Checksum").ifEmpty { null },
                        sizeBytes = c.optString("size").toLongOrNull() ?: 0,
                    )
                }
            }
        }
        return result
    }

    /**
     * Downloads [file] into [part], continuing an earlier partial download when the server allows.
     * [onBytes] gets the bytes written so far. Returns when [part] holds the whole file.
     */
    suspend fun download(file: RemoteFile, part: File, onBytes: (Long) -> Unit) {
        if (part.length() > file.sizeBytes) part.delete()
        val start = part.length()
        if (start == file.sizeBytes && start > 0) return
        val conn = open("$API/files/${enc(file.id)}?alt=media&supportsAllDrives=true")
        try {
            if (start > 0) conn.setRequestProperty("Range", "bytes=$start-")
            val code = conn.responseCode
            if (code != 200 && code != 206) fail(conn, code)
            val append = code == 206
            var written = if (append) start else 0L
            conn.inputStream.use { input ->
                FileOutputStream(part, append).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        written += n
                        onBytes(written)
                    }
                }
            }
        } catch (e: DriveException) {
            throw e
        } catch (e: IOException) {
            throw DriveException(DriveError.NETWORK, cause = e)
        } finally {
            conn.disconnect()
        }
    }

    private fun query(q: String, fields: String): List<JSONObject> {
        val out = mutableListOf<JSONObject>()
        var page: String? = null
        do {
            val url = buildString {
                append("$API/files?pageSize=1000&supportsAllDrives=true&includeItemsFromAllDrives=true")
                append("&q=").append(enc(q))
                append("&fields=").append(enc("nextPageToken,$fields"))
                page?.let { append("&pageToken=").append(enc(it)) }
            }
            val o = getJson(url)
            val files = o.optJSONArray("files")
            if (files != null) for (i in 0 until files.length()) out += files.getJSONObject(i)
            page = o.optString("nextPageToken").ifEmpty { null }
        } while (page != null)
        return out
    }

    private fun getJson(url: String): JSONObject {
        val conn = open(url)
        try {
            val code = conn.responseCode
            if (code != 200) fail(conn, code)
            return JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } catch (e: DriveException) {
            throw e
        } catch (e: IOException) {
            throw DriveException(DriveError.NETWORK, cause = e)
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection = try {
        val bearer = accessToken()
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Authorization", "Bearer $bearer")
        }
    } catch (e: DriveException) {
        throw e
    } catch (e: IOException) {
        throw DriveException(DriveError.NETWORK, cause = e)
    }

    private fun fail(conn: HttpURLConnection, code: Int): Nothing {
        runCatching { conn.errorStream?.close() }
        if (code == 401) token = null
        throw DriveException(
            when (code) {
                401, 403 -> DriveError.AUTH
                404 -> DriveError.FOLDER_GONE
                else -> DriveError.HTTP
            },
            code,
        )
    }

    @Synchronized
    private fun accessToken(): String {
        val now = System.currentTimeMillis()
        token?.takeIf { now < tokenExpiresAtMs }?.let { return it }
        // A rejected assertion is usually a wrong clock: retry once with the server's time.
        val response = requestToken() ?: requestToken() ?: throw DriveException(DriveError.AUTH)
        token = response.getString("access_token")
        tokenExpiresAtMs = now + (response.optLong("expires_in", 3600) - 120) * 1000
        return token!!
    }

    /** Null when the assertion was refused; [clockOffsetMs] is then corrected from the reply. */
    private fun requestToken(): JSONObject? {
        val nowSeconds = (System.currentTimeMillis() + clockOffsetMs) / 1000
        val assertion = serviceAccountAssertion(key.privateKey, key.clientEmail, key.tokenUri, SCOPE, nowSeconds)
        val body = "grant_type=${enc(GRANT_TYPE)}&assertion=${enc(assertion)}"
        val conn = (URL(key.tokenUri).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            if (code == 200) return JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            runCatching { conn.errorStream?.close() }
            if (code != 400) throw DriveException(DriveError.AUTH, code)
            val serverTime = conn.date
            val offset = if (serverTime > 0) serverTime - System.currentTimeMillis() else 0L
            if (kotlin.math.abs(offset - clockOffsetMs) < CLOCK_TOLERANCE_MS) throw DriveException(DriveError.AUTH, code)
            clockOffsetMs = offset
            return null
        } catch (e: DriveException) {
            throw e
        } catch (e: IOException) {
            throw DriveException(DriveError.NETWORK, cause = e)
        } finally {
            conn.disconnect()
        }
    }

    private companion object {
        const val API = "https://www.googleapis.com/drive/v3"
        const val SCOPE = "https://www.googleapis.com/auth/drive.readonly"
        const val GRANT_TYPE = "urn:ietf:params:oauth:grant-type:jwt-bearer"
        const val FOLDER_MIME = "application/vnd.google-apps.folder"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val CLOCK_TOLERANCE_MS = 60_000L

        fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    }
}
