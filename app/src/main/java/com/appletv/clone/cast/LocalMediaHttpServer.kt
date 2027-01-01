package com.appletv.clone.cast

import android.content.Context
import android.net.Uri
import com.appletv.clone.data.GoogleDriveRepository
import kotlinx.coroutines.runBlocking
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.security.SecureRandom
import java.util.concurrent.Executors

data class CastMediaSource(
    val uri: String,
    val title: String,
    val mimeType: String,
    val headers: Map<String, String> = emptyMap()
)

/**
 * Embedded LAN HTTP/1.1 Range server (binds 0.0.0.0, advertises Wi-Fi IPv4) that bridges
 * content:// (MediaStore/SAF), file:// (offline downloads), Google Drive Bearer streams,
 * Jellyfin/Plex/WebDAV auth streams, and M7 127.0.0.1 SMB proxy URLs to DLNA Smart TVs.
 */
object LocalMediaHttpServer {

    private val executor = Executors.newCachedThreadPool()
    private val rng = SecureRandom()

    @Volatile
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var boundPort: Int = -1
    @Volatile
    private var activeToken: String? = null
    @Volatile
    private var activeSource: CastMediaSource? = null
    @Volatile
    private var appContext: Context? = null

    fun resolveLanIpv4(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = mutableListOf<Pair<Int, String>>()
            for (ni in interfaces) {
                if (!ni.isUp || ni.isLoopback || ni.isVirtual) continue
                val name = ni.name.orEmpty().lowercase()
                if (name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("rmnet") || name.startsWith("ccmni")) {
                    continue
                }
                val priority = when {
                    name.startsWith("wlan") -> 0
                    name.startsWith("eth") -> 1
                    name.startsWith("ap") -> 2
                    else -> 3
                }
                for (addr in ni.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        addr.hostAddress?.let { candidates.add(priority to it) }
                    }
                }
            }
            candidates.minByOrNull { it.first }?.second
        }.getOrNull()
    }

    @Synchronized
    fun startAndRegister(context: Context, source: CastMediaSource): String? {
        val lanIp = resolveLanIpv4() ?: return null
        appContext = context.applicationContext
        val port = ensureStarted()
        val tokenBytes = ByteArray(16).also { rng.nextBytes(it) }
        val token = tokenBytes.joinToString("") { "%02x".format(it) }
        activeToken = token
        activeSource = source
        val ext = extensionForMime(source.mimeType, source.uri)
        return "http://$lanIp:$port/cast/$token/stream.$ext"
    }

    @Synchronized
    fun stop() {
        activeToken = null
        activeSource = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        boundPort = -1
    }

    @Synchronized
    private fun ensureStarted(): Int {
        if (serverSocket != null && serverSocket?.isClosed == false && boundPort > 0) {
            return boundPort
        }
        val socket = ServerSocket(0, 16, InetAddress.getByName("0.0.0.0"))
        serverSocket = socket
        boundPort = socket.localPort
        executor.execute {
            while (!socket.isClosed) {
                try {
                    val client = socket.accept()
                    executor.execute { handleClient(client) }
                } catch (_: Throwable) {
                    if (socket.isClosed) break
                }
            }
        }
        return boundPort
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            try {
                sock.soTimeout = 20_000
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val reqPath = parts[1].substringBefore("?")
                var rangeHeader: String? = null
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) break
                    if (line.startsWith("Range:", ignoreCase = true)) {
                        rangeHeader = line.substringAfter(":").trim()
                    }
                }

                val out = sock.getOutputStream()
                val expectedToken = activeToken
                val source = activeSource
                val ctx = appContext
                if (expectedToken == null || source == null || ctx == null || !reqPath.startsWith("/cast/$expectedToken/")) {
                    writeSimple(out, "404 Not Found", "Cast session expired")
                    return
                }

                val headOnly = method == "HEAD"
                when {
                    source.uri.startsWith("content://", ignoreCase = true) ->
                        serveContentUri(ctx, source, headOnly, rangeHeader, out)
                    source.uri.startsWith("file://", ignoreCase = true) ->
                        serveLocalFile(File(Uri.parse(source.uri).path.orEmpty()), source.mimeType, headOnly, rangeHeader, out)
                    source.uri.startsWith("http://", ignoreCase = true) || source.uri.startsWith("https://", ignoreCase = true) ->
                        proxyHttpStream(ctx, source, headOnly, rangeHeader, out)
                    else ->
                        serveLocalFile(File(source.uri), source.mimeType, headOnly, rangeHeader, out)
                }
            } catch (_: Throwable) {
                // Normal when TV cancels or seeks
            }
        }
    }

    private fun serveContentUri(
        context: Context,
        source: CastMediaSource,
        headOnly: Boolean,
        rangeHeader: String?,
        out: OutputStream
    ) {
        val afd = context.contentResolver.openAssetFileDescriptor(Uri.parse(source.uri), "r") ?: run {
            writeSimple(out, "404 Not Found", "Unable to open media URI")
            return
        }
        afd.use { descriptor ->
            val totalLen = descriptor.length
            if (totalLen <= 0L) {
                writeSimple(out, "500 Internal Server Error", "Unknown content length")
                return
            }
            val (start, end, isPartial) = parseRange(rangeHeader, totalLen)
            val contentLen = (end - start + 1L).coerceAtLeast(0L)
            writeMediaHeaders(out, source.mimeType, totalLen, start, end, contentLen, isPartial)
            if (headOnly || contentLen <= 0L) return

            FileInputStream(descriptor.fileDescriptor).use { fis ->
                val channel = fis.channel
                channel.position(descriptor.startOffset + start)
                val buf = ByteArray(64 * 1024)
                var remaining = contentLen
                while (remaining > 0L) {
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val read = fis.read(buf, 0, toRead)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    remaining -= read
                }
                out.flush()
            }
        }
    }

    private fun serveLocalFile(
        file: File,
        mimeType: String,
        headOnly: Boolean,
        rangeHeader: String?,
        out: OutputStream
    ) {
        if (!file.exists() || !file.isFile) {
            writeSimple(out, "404 Not Found", "File not found")
            return
        }
        val totalLen = file.length()
        val (start, end, isPartial) = parseRange(rangeHeader, totalLen)
        val contentLen = (end - start + 1L).coerceAtLeast(0L)
        writeMediaHeaders(out, mimeType, totalLen, start, end, contentLen, isPartial)
        if (headOnly || contentLen <= 0L) return

        RandomAccessFile(file, "r").use { raf ->
            raf.seek(start)
            val buf = ByteArray(64 * 1024)
            var remaining = contentLen
            while (remaining > 0L) {
                val toRead = minOf(buf.size.toLong(), remaining).toInt()
                val read = raf.read(buf, 0, toRead)
                if (read <= 0) break
                out.write(buf, 0, read)
                remaining -= read
            }
            out.flush()
        }
    }

    private fun proxyHttpStream(
        context: Context,
        source: CastMediaSource,
        headOnly: Boolean,
        rangeHeader: String?,
        out: OutputStream
    ) {
        var conn: HttpURLConnection? = null
        try {
            val headers = source.headers.toMutableMap()
            if (source.uri.startsWith("https://www.googleapis.com/drive/v3/files/") &&
                headers["Authorization"].isNullOrBlank()
            ) {
                val fresh = runBlocking { GoogleDriveRepository.resolveValidAccessToken(context).getOrNull() }
                if (!fresh.isNullOrBlank()) headers["Authorization"] = "Bearer $fresh"
            }

            conn = (URL(source.uri).openConnection() as HttpURLConnection).apply {
                requestMethod = if (headOnly) "HEAD" else "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (!rangeHeader.isNullOrBlank()) {
                    setRequestProperty("Range", rangeHeader)
                }
            }

            val code = conn.responseCode
            val contentLength = conn.contentLengthLong
            val contentRange = conn.getHeaderField("Content-Range")
            val upstreamMime = conn.contentType?.substringBefore(";")?.takeIf { it.isNotBlank() } ?: source.mimeType
            val sb = StringBuilder()
            sb.append("HTTP/1.1 $code ${if (code == 206) "Partial Content" else "OK"}\r\n")
            sb.append("Content-Type: $upstreamMime\r\n")
            sb.append("Accept-Ranges: bytes\r\n")
            sb.append("transferMode.dlna.org: Streaming\r\n")
            if (!contentRange.isNullOrBlank()) sb.append("Content-Range: $contentRange\r\n")
            if (contentLength >= 0L) sb.append("Content-Length: $contentLength\r\n")
            sb.append("Connection: close\r\n\r\n")
            out.write(sb.toString().toByteArray(Charsets.UTF_8))
            out.flush()
            if (headOnly || code !in 200..299) return

            conn.inputStream.use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                }
                out.flush()
            }
        } catch (t: Throwable) {
            runCatching { writeSimple(out, "502 Bad Gateway", t.message ?: "Proxy error") }
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun writeMediaHeaders(
        out: OutputStream,
        mimeType: String,
        totalLen: Long,
        start: Long,
        end: Long,
        contentLen: Long,
        isPartial: Boolean
    ) {
        val sb = StringBuilder()
        if (isPartial) {
            sb.append("HTTP/1.1 206 Partial Content\r\n")
            sb.append("Content-Range: bytes $start-$end/$totalLen\r\n")
        } else {
            sb.append("HTTP/1.1 200 OK\r\n")
        }
        sb.append("Content-Type: $mimeType\r\n")
        sb.append("Accept-Ranges: bytes\r\n")
        sb.append("transferMode.dlna.org: Streaming\r\n")
        sb.append("contentFeatures.dlna.org: DLNA.ORG_OP=01;DLNA.ORG_FLAGS=01700000000000000000000000000000\r\n")
        sb.append("Content-Length: $contentLen\r\n")
        sb.append("Connection: close\r\n\r\n")
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
        out.flush()
    }

    private fun parseRange(rangeHeader: String?, totalLen: Long): Triple<Long, Long, Boolean> {
        if (rangeHeader.isNullOrBlank() || !rangeHeader.startsWith("bytes=") || totalLen <= 0L) {
            return Triple(0L, (totalLen - 1L).coerceAtLeast(0L), false)
        }
        val spec = rangeHeader.removePrefix("bytes=").substringBefore(",").trim()
        val startStr = spec.substringBefore("-").trim()
        val endStr = spec.substringAfter("-", "").trim()
        val start = startStr.toLongOrNull()?.coerceIn(0L, (totalLen - 1L).coerceAtLeast(0L)) ?: 0L
        val end = endStr.toLongOrNull()?.coerceIn(start, (totalLen - 1L).coerceAtLeast(start))
            ?: (totalLen - 1L).coerceAtLeast(start)
        return Triple(start, end, true)
    }

    private fun writeSimple(out: OutputStream, status: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val hdr = "HTTP/1.1 $status\r\nContent-Type: text/plain\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(hdr.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    fun guessMimeType(uri: String, fileName: String? = null): String {
        val candidate = (fileName ?: uri.substringBefore("?")).substringAfterLast('.', "").lowercase()
        return when (candidate) {
            "mkv" -> "video/x-matroska"
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"
            "ts", "m2ts" -> "video/mp2t"
            else -> "video/mp4"
        }
    }

    private fun extensionForMime(mime: String, uri: String): String = when {
        mime.contains("matroska", true) -> "mkv"
        mime.contains("webm", true) -> "webm"
        mime.contains("quicktime", true) -> "mov"
        mime.contains("mp2t", true) -> "ts"
        uri.substringBefore("?").endsWith(".mkv", true) -> "mkv"
        else -> "mp4"
    }
}
