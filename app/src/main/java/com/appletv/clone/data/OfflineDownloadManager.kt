package com.appletv.clone.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

enum class OfflineDownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED
}

@Immutable
data class OfflineDownloadEntry(
    val key: String,
    val titleId: String,
    val episodeId: String?,
    val titleName: String,
    val episodeLabel: String?,
    val posterUrl: String?,
    val sourceUrl: String,
    val localFilePath: String,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val status: OfflineDownloadStatus = OfflineDownloadStatus.QUEUED,
    val errorMessage: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = when {
            status == OfflineDownloadStatus.COMPLETED -> 1f
            totalBytes > 0L -> (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    val sizeLabel: String
        get() {
            val bytes = if (status == OfflineDownloadStatus.COMPLETED && bytesDownloaded > 0L) {
                bytesDownloaded
            } else if (totalBytes > 0L) {
                totalBytes
            } else {
                bytesDownloaded
            }
            if (bytes <= 0L) return ""
            val mb = bytes / (1024.0 * 1024.0)
            return if (mb >= 1024.0) String.format("%.2f GB", mb / 1024.0) else String.format("%.0f MB", mb)
        }
}

object OfflineDownloadManager {

    private const val MANIFEST_FILE = "offline_downloads_manifest.json"

    fun canonicalKey(titleId: String, episodeId: String?): String =
        if (episodeId.isNullOrBlank()) titleId else "$titleId::$episodeId"

    fun offlineDir(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        return File(base, "offline").apply { if (!exists()) mkdirs() }
    }

    fun buildTargetFile(context: Context, key: String, sourceUrl: String): File {
        val safeName = key.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80)
        val urlPath = sourceUrl.substringBefore("?").substringAfterLast('/')
        val ext = urlPath.substringAfterLast('.', "").lowercase()
            .takeIf { it in setOf("mkv", "mp4", "m4v", "mov", "webm", "ts") }
            ?: "mp4"
        return File(offlineDir(context), "${safeName}.$ext")
    }

    fun resolveLocalFileUri(entry: OfflineDownloadEntry?): String? {
        if (entry == null || entry.status != OfflineDownloadStatus.COMPLETED) return null
        val file = File(entry.localFilePath)
        if (!file.exists() || file.length() <= 0L) return null
        return Uri.fromFile(file).toString()
    }

    suspend fun loadManifest(context: Context): Map<String, OfflineDownloadEntry> = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, MANIFEST_FILE)
        if (!file.exists()) return@withContext emptyMap()
        runCatching {
            val arr = JSONArray(file.readText())
            val out = linkedMapOf<String, OfflineDownloadEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val key = o.optString("key")
                if (key.isBlank()) continue
                val statusName = o.optString("status", OfflineDownloadStatus.FAILED.name)
                var status = runCatching { OfflineDownloadStatus.valueOf(statusName) }
                    .getOrDefault(OfflineDownloadStatus.FAILED)
                val path = o.optString("localFilePath")
                // Interrupted downloads from a prior app kill become FAILED so user can retry cleanly
                if (status == OfflineDownloadStatus.DOWNLOADING || status == OfflineDownloadStatus.QUEUED) {
                    status = OfflineDownloadStatus.FAILED
                }
                if (status == OfflineDownloadStatus.COMPLETED && !File(path).exists()) {
                    continue
                }
                out[key] = OfflineDownloadEntry(
                    key = key,
                    titleId = o.optString("titleId"),
                    episodeId = o.optString("episodeId").takeIf { it.isNotBlank() },
                    titleName = o.optString("titleName"),
                    episodeLabel = o.optString("episodeLabel").takeIf { it.isNotBlank() },
                    posterUrl = o.optString("posterUrl").takeIf { it.isNotBlank() },
                    sourceUrl = o.optString("sourceUrl"),
                    localFilePath = path,
                    bytesDownloaded = o.optLong("bytesDownloaded", 0L),
                    totalBytes = o.optLong("totalBytes", -1L),
                    status = status,
                    errorMessage = o.optString("errorMessage").takeIf { it.isNotBlank() },
                    updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
                )
            }
            out
        }.getOrDefault(emptyMap())
    }

    suspend fun saveManifest(context: Context, entries: Map<String, OfflineDownloadEntry>) = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray()
            entries.values.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("key", e.key)
                        put("titleId", e.titleId)
                        put("episodeId", e.episodeId.orEmpty())
                        put("titleName", e.titleName)
                        put("episodeLabel", e.episodeLabel.orEmpty())
                        put("posterUrl", e.posterUrl.orEmpty())
                        put("sourceUrl", e.sourceUrl)
                        put("localFilePath", e.localFilePath)
                        put("bytesDownloaded", e.bytesDownloaded)
                        put("totalBytes", e.totalBytes)
                        put("status", e.status.name)
                        put("errorMessage", e.errorMessage.orEmpty())
                        put("updatedAtMs", e.updatedAtMs)
                    }
                )
            }
            File(context.filesDir, MANIFEST_FILE).writeText(arr.toString())
        }
    }

    fun deleteFiles(entry: OfflineDownloadEntry?) {
        if (entry == null) return
        runCatching {
            val target = File(entry.localFilePath)
            if (target.exists()) target.delete()
            val part = File("${entry.localFilePath}.part")
            if (part.exists()) part.delete()
        }
    }

    suspend fun downloadStream(
        context: Context,
        entry: OfflineDownloadEntry,
        headers: Map<String, String>,
        onProgress: (OfflineDownloadEntry) -> Unit
    ): Result<OfflineDownloadEntry> = withContext(Dispatchers.IO) {
        val targetFile = File(entry.localFilePath)
        val partFile = File("${entry.localFilePath}.part")
        var conn: HttpURLConnection? = null
        try {
            targetFile.parentFile?.mkdirs()
            if (partFile.exists()) partFile.delete()

            val effectiveHeaders = headers.toMutableMap()
            if (entry.sourceUrl.startsWith("https://www.googleapis.com/drive/v3/files/") &&
                effectiveHeaders["Authorization"].isNullOrBlank()
            ) {
                val token = GoogleDriveRepository.resolveValidAccessToken(context).getOrNull()
                if (!token.isNullOrBlank()) {
                    effectiveHeaders["Authorization"] = "Bearer $token"
                }
            }

            conn = (URL(entry.sourceUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                effectiveHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }

            val totalBytes = conn.contentLengthLong
            var downloaded = 0L
            var lastEmitMs = 0L

            onProgress(
                entry.copy(
                    status = OfflineDownloadStatus.DOWNLOADING,
                    bytesDownloaded = 0L,
                    totalBytes = totalBytes,
                    errorMessage = null,
                    updatedAtMs = System.currentTimeMillis()
                )
            )

            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 250L) {
                            lastEmitMs = now
                            onProgress(
                                entry.copy(
                                    status = OfflineDownloadStatus.DOWNLOADING,
                                    bytesDownloaded = downloaded,
                                    totalBytes = totalBytes,
                                    updatedAtMs = now
                                )
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            val completed = entry.copy(
                status = OfflineDownloadStatus.COMPLETED,
                bytesDownloaded = targetFile.length(),
                totalBytes = targetFile.length(),
                errorMessage = null,
                updatedAtMs = System.currentTimeMillis()
            )
            onProgress(completed)
            Result.success(completed)
        } catch (t: Throwable) {
            runCatching { if (partFile.exists()) partFile.delete() }
            Result.failure(t)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}
