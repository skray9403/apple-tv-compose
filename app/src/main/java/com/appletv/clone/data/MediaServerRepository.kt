package com.appletv.clone.data

import android.util.Base64
import androidx.compose.ui.graphics.Color
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.EnumSet
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.regex.Pattern

enum class MediaServerType(val label: String) {
    JELLYFIN("Jellyfin"),
    PLEX("Plex"),
    WEBDAV("WebDAV"),
    SMB("SMB")
}

data class MediaServerConfig(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val type: MediaServerType,
    val url: String,
    val username: String = "",
    val password: String = "",
    val token: String = "",
    val shareName: String = ""
)

data class SmbStreamTarget(
    val host: String,
    val share: String,
    val path: String,
    val username: String,
    val password: String,
    val domain: String = ""
)

/**
 * Lightweight loopback-only (127.0.0.1) HTTP/1.1 Range server that bridges SMBv2/v3 files
 * via smbj into seekable HTTP URLs for Media3 ExoPlayer and OfflineDownloadManager.
 */
object SmbHttpBridge {
    private val targets = ConcurrentHashMap<String, SmbStreamTarget>()
    private val executor = Executors.newCachedThreadPool()
    @Volatile
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var boundPort: Int = -1

    @Synchronized
    private fun ensureStarted(): Int {
        if (serverSocket != null && serverSocket?.isClosed == false && boundPort > 0) {
            return boundPort
        }
        val socket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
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

    fun register(target: SmbStreamTarget): String {
        val port = ensureStarted()
        val key = "${target.host}/${target.share}/${target.path}".hashCode().toUInt().toString(16)
        targets[key] = target
        return "http://127.0.0.1:$port/smb/$key"
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            try {
                sock.soTimeout = 15_000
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
                val token = reqPath.removePrefix("/smb/").trim('/')
                val target = targets[token]
                if (target == null) {
                    writeSimpleResponse(out, "404 Not Found", "Not found")
                    return
                }
                streamSmbFile(target, method == "HEAD", rangeHeader, out)
            } catch (_: Throwable) {
                // Client closed connection (normal during ExoPlayer seeks)
            }
        }
    }

    private fun streamSmbFile(
        target: SmbStreamTarget,
        headOnly: Boolean,
        rangeHeader: String?,
        out: OutputStream
    ) {
        val smbClient = SMBClient()
        try {
            smbClient.connect(target.host).use { conn ->
                val auth = if (target.username.isBlank()) {
                    AuthenticationContext.guest()
                } else {
                    AuthenticationContext(target.username, target.password.toCharArray(), target.domain)
                }
                conn.authenticate(auth).use { session ->
                    val share = session.connectShare(target.share) as? DiskShare ?: run {
                        writeSimpleResponse(out, "404 Not Found", "Share unavailable")
                        return
                    }
                    share.use { disk ->
                        val smbPath = target.path.trimStart('/', '\\').replace('/', '\\')
                        val file = disk.openFile(
                            smbPath,
                            EnumSet.of(AccessMask.GENERIC_READ),
                            null,
                            SMB2ShareAccess.ALL,
                            SMB2CreateDisposition.FILE_OPEN,
                            null
                        )
                        file.use { f ->
                            val totalLen = f.fileInformation.standardInformation.endOfFile
                            val (start, end, isPartial) = parseRange(rangeHeader, totalLen)
                            val contentLen = (end - start + 1L).coerceAtLeast(0L)
                            val mime = guessVideoMime(smbPath)
                            val sb = StringBuilder()
                            if (isPartial) {
                                sb.append("HTTP/1.1 206 Partial Content\r\n")
                                sb.append("Content-Range: bytes $start-$end/$totalLen\r\n")
                            } else {
                                sb.append("HTTP/1.1 200 OK\r\n")
                            }
                            sb.append("Content-Type: $mime\r\n")
                            sb.append("Accept-Ranges: bytes\r\n")
                            sb.append("Content-Length: $contentLen\r\n")
                            sb.append("Connection: close\r\n\r\n")
                            out.write(sb.toString().toByteArray(Charsets.UTF_8))
                            out.flush()
                            if (headOnly || contentLen <= 0L) return

                            val buf = ByteArray(64 * 1024)
                            var offset = start
                            var remaining = contentLen
                            while (remaining > 0L) {
                                val toRead = minOf(buf.size.toLong(), remaining).toInt()
                                val read = f.read(buf, offset, 0, toRead)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                offset += read
                                remaining -= read
                            }
                            out.flush()
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            runCatching { writeSimpleResponse(out, "502 Bad Gateway", t.message ?: "SMB error") }
        } finally {
            runCatching { smbClient.close() }
        }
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

    private fun writeSimpleResponse(out: OutputStream, status: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val hdr = "HTTP/1.1 $status\r\nContent-Type: text/plain\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(hdr.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun guessVideoMime(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "mkv" -> "video/x-matroska"
        "mp4", "m4v" -> "video/mp4"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        "avi" -> "video/x-msvideo"
        "ts", "m2ts" -> "video/mp2t"
        else -> "application/octet-stream"
    }
}

object MediaServerRepository {

    private val VIDEO_EXTENSIONS = setOf("mkv", "mp4", "m4v", "mov", "webm", "avi", "ts", "m2ts")

    fun serializeServers(servers: List<MediaServerConfig>): String {
        val arr = JSONArray()
        servers.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("type", s.type.name)
                    put("url", s.url)
                    put("username", s.username)
                    put("password", s.password)
                    put("token", s.token)
                    put("shareName", s.shareName)
                }
            )
        }
        return arr.toString()
    }

    fun deserializeServers(raw: String): List<MediaServerConfig> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val typeName = o.optString("type", MediaServerType.JELLYFIN.name)
                    val type = runCatching { MediaServerType.valueOf(typeName) }.getOrDefault(MediaServerType.JELLYFIN)
                    add(
                        MediaServerConfig(
                            id = o.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
                            name = o.optString("name", type.label),
                            type = type,
                            url = o.optString("url"),
                            username = o.optString("username"),
                            password = o.optString("password"),
                            token = o.optString("token"),
                            shareName = o.optString("shareName")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun syncServer(config: MediaServerConfig): Result<List<MediaTitle>> = withContext(Dispatchers.IO) {
        runCatching {
            when (config.type) {
                MediaServerType.JELLYFIN -> syncJellyfin(config)
                MediaServerType.PLEX -> syncPlex(config)
                MediaServerType.WEBDAV -> syncWebDav(config)
                MediaServerType.SMB -> syncSmb(config)
            }
        }
    }

    private fun syncJellyfin(config: MediaServerConfig): List<MediaTitle> {
        val baseUrl = normalizeHttpUrl(config.url)
        var accessToken = config.token.trim()
        var userId = ""

        if (accessToken.isBlank() && config.username.isNotBlank()) {
            val authBody = JSONObject().apply {
                put("Username", config.username)
                put("Pw", config.password)
            }.toString()
            val authResp = httpRequest(
                url = "$baseUrl/Users/AuthenticateByName",
                method = "POST",
                headers = mapOf(
                    "Content-Type" to "application/json",
                    "X-Emby-Authorization" to "MediaBrowser Client=\"AppleTVCompose\", Device=\"Android\", DeviceId=\"appletv-compose\", Version=\"3.2.0\""
                ),
                body = authBody
            )
            val authJson = JSONObject(authResp)
            accessToken = authJson.optString("AccessToken")
            userId = authJson.optJSONObject("User")?.optString("Id").orEmpty()
        }

        if (accessToken.isBlank()) {
            throw IllegalArgumentException("Jellyfin API key or username/password required")
        }

        val headers = mapOf(
            "X-Emby-Token" to accessToken,
            "Accept" to "application/json"
        )

        if (userId.isBlank()) {
            val usersArr = JSONArray(httpRequest("$baseUrl/Users", "GET", headers))
            userId = usersArr.optJSONObject(0)?.optString("Id").orEmpty()
        }

        val itemsEndpoint = if (userId.isNotBlank()) {
            "$baseUrl/Users/$userId/Items?IncludeItemTypes=Movie,Series&Recursive=true&Fields=Overview,Genres,ProviderIds,RunTimeTicks&SortBy=DateCreated&SortOrder=Descending&Limit=60"
        } else {
            "$baseUrl/Items?IncludeItemTypes=Movie,Series&Recursive=true&Fields=Overview,Genres,ProviderIds,RunTimeTicks&SortBy=DateCreated&SortOrder=Descending&Limit=60"
        }

        val itemsJson = JSONObject(httpRequest(itemsEndpoint, "GET", headers))
        val items = itemsJson.optJSONArray("Items") ?: JSONArray()
        val encodedToken = URLEncoder.encode(accessToken, "UTF-8")
        val results = mutableListOf<MediaTitle>()

        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val itemId = item.optString("Id")
            if (itemId.isBlank()) continue
            val itemType = item.optString("Type", "Movie")
            val name = item.optString("Name", "Untitled")
            val year = item.optInt("ProductionYear", 0)
            val overview = item.optString("Overview", "")
            val genresArr = item.optJSONArray("Genres")
            val genre = genresArr?.optString(0).orEmpty().ifBlank { if (itemType == "Series") "Series" else "Movie" }
            val rating = item.optString("OfficialRating", "NR").ifBlank { "NR" }
            val runtimeMin = (item.optLong("RunTimeTicks", 0L) / 600_000_000L).toInt().coerceAtLeast(0)
            val providerIds = item.optJSONObject("ProviderIds")
            val imdbId = providerIds?.optString("Imdb")?.takeIf { it.isNotBlank() }
            val tmdbId = providerIds?.optString("Tmdb")?.toIntOrNull()
            val posterUrl = "$baseUrl/Items/$itemId/Images/Primary?maxWidth=600&api_key=$encodedToken"
            val backdropUrl = "$baseUrl/Items/$itemId/Images/Backdrop/0?maxWidth=1280&api_key=$encodedToken"

            val episodes = if (itemType.equals("Series", ignoreCase = true)) {
                fetchJellyfinEpisodes(baseUrl, itemId, userId, headers, encodedToken)
            } else {
                emptyList()
            }

            val streamUrl = if (itemType.equals("Series", ignoreCase = true)) {
                episodes.firstOrNull()?.localUri
            } else {
                "$baseUrl/Videos/$itemId/stream?static=true&api_key=$encodedToken"
            }

            results.add(
                MediaTitle(
                    id = "jf_${config.id}_$itemId",
                    title = name,
                    eyebrow = config.name.uppercase(),
                    category = if (itemType.equals("Series", ignoreCase = true)) "TV Show" else "Movie",
                    genre = genre,
                    rating = rating,
                    year = year,
                    runtimeLabel = if (runtimeMin > 0) "${runtimeMin}m" else if (episodes.isNotEmpty()) "${episodes.size} Episodes" else "",
                    synopsis = overview.ifBlank { "Streaming from ${config.name} (Jellyfin)." },
                    heroTint = Color(0xFF1A2233),
                    artPrimary = Color(0xFF1C2740),
                    artSecondary = Color(0xFF0E131F),
                    artHighlight = Color(0xFF4D7CFE),
                    seasonsCount = episodes.map { it.seasonNumber }.distinct().size.coerceAtLeast(1),
                    resumeLabel = if (episodes.isNotEmpty()) "Play S${episodes.first().seasonNumber} E${episodes.first().episodeNumber}" else "Play",
                    episodes = episodes,
                    tmdbId = tmdbId,
                    tmdbMediaType = if (itemType.equals("Series", ignoreCase = true)) "tv" else "movie",
                    posterUrl = posterUrl,
                    backdropUrl = backdropUrl,
                    localUri = streamUrl,
                    fileName = name,
                    sourceType = "JELLYFIN",
                    imdbId = imdbId,
                    streamHeaders = mapOf("X-Emby-Token" to accessToken)
                )
            )
        }
        return results
    }

    private fun fetchJellyfinEpisodes(
        baseUrl: String,
        seriesId: String,
        userId: String,
        headers: Map<String, String>,
        encodedToken: String
    ): List<EpisodeItem> = runCatching {
        val userQuery = if (userId.isNotBlank()) "&UserId=$userId" else ""
        val raw = httpRequest("$baseUrl/Shows/$seriesId/Episodes?Fields=Overview,RunTimeTicks$userQuery&Limit=80", "GET", headers)
        val arr = JSONObject(raw).optJSONArray("Items") ?: return emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val ep = arr.optJSONObject(i) ?: continue
                val epId = ep.optString("Id")
                if (epId.isBlank()) continue
                val season = ep.optInt("ParentIndexNumber", 1).coerceAtLeast(1)
                val num = ep.optInt("IndexNumber", i + 1).coerceAtLeast(1)
                val dur = (ep.optLong("RunTimeTicks", 0L) / 600_000_000L).toInt().coerceAtLeast(1)
                add(
                    EpisodeItem(
                        id = "jf_ep_$epId",
                        seasonNumber = season,
                        episodeNumber = num,
                        title = ep.optString("Name", "Episode $num"),
                        synopsis = ep.optString("Overview", ""),
                        durationMin = dur,
                        accentTop = Color(0xFF1F2B44),
                        accentBottom = Color(0xFF0E131F),
                        stillUrl = "$baseUrl/Items/$epId/Images/Primary?maxWidth=640&api_key=$encodedToken",
                        localUri = "$baseUrl/Videos/$epId/stream?static=true&api_key=$encodedToken"
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun syncPlex(config: MediaServerConfig): List<MediaTitle> {
        val baseUrl = normalizeHttpUrl(config.url)
        val token = config.token.trim()
        if (token.isBlank()) throw IllegalArgumentException("X-Plex-Token is required")
        val headers = mapOf(
            "X-Plex-Token" to token,
            "Accept" to "application/json"
        )
        val encodedToken = URLEncoder.encode(token, "UTF-8")
        val sectionsJson = JSONObject(httpRequest("$baseUrl/library/sections", "GET", headers))
        val dirs = sectionsJson.optJSONObject("MediaContainer")?.optJSONArray("Directory") ?: JSONArray()
        val results = mutableListOf<MediaTitle>()

        for (s in 0 until dirs.length()) {
            val dir = dirs.optJSONObject(s) ?: continue
            val sectionType = dir.optString("type")
            if (sectionType != "movie" && sectionType != "show") continue
            val key = dir.optString("key")
            if (key.isBlank()) continue
            val allJson = JSONObject(httpRequest("$baseUrl/library/sections/$key/all", "GET", headers))
            val metas = allJson.optJSONObject("MediaContainer")?.optJSONArray("Metadata") ?: continue

            for (i in 0 until minOf(metas.length(), 45)) {
                val m = metas.optJSONObject(i) ?: continue
                val ratingKey = m.optString("ratingKey")
                if (ratingKey.isBlank()) continue
                val isShow = sectionType == "show"
                val title = m.optString("title", "Untitled")
                val year = m.optInt("year", 0)
                val summary = m.optString("summary", "")
                val contentRating = m.optString("contentRating", "NR").ifBlank { "NR" }
                val durMin = (m.optLong("duration", 0L) / 60_000L).toInt().coerceAtLeast(0)
                val thumbPath = m.optString("thumb")
                val artPath = m.optString("art")
                val posterUrl = if (thumbPath.isNotBlank()) "$baseUrl$thumbPath?X-Plex-Token=$encodedToken" else null
                val backdropUrl = if (artPath.isNotBlank()) "$baseUrl$artPath?X-Plex-Token=$encodedToken" else posterUrl

                val episodes = if (isShow) {
                    fetchPlexEpisodes(baseUrl, ratingKey, headers, encodedToken)
                } else {
                    emptyList()
                }
                val partKey = m.optJSONArray("Media")?.optJSONObject(0)
                    ?.optJSONArray("Part")?.optJSONObject(0)?.optString("key").orEmpty()
                val streamUrl = if (isShow) {
                    episodes.firstOrNull()?.localUri
                } else if (partKey.isNotBlank()) {
                    "$baseUrl$partKey?X-Plex-Token=$encodedToken"
                } else null

                results.add(
                    MediaTitle(
                        id = "plex_${config.id}_$ratingKey",
                        title = title,
                        eyebrow = config.name.uppercase(),
                        category = if (isShow) "TV Show" else "Movie",
                        genre = if (isShow) "Series" else "Movie",
                        rating = contentRating,
                        year = year,
                        runtimeLabel = if (durMin > 0) "${durMin}m" else if (episodes.isNotEmpty()) "${episodes.size} Episodes" else "",
                        synopsis = summary.ifBlank { "Streaming from ${config.name} (Plex)." },
                        heroTint = Color(0xFF2B2214),
                        artPrimary = Color(0xFF3A2D18),
                        artSecondary = Color(0xFF14110B),
                        artHighlight = Color(0xFFE5A00D),
                        seasonsCount = episodes.map { it.seasonNumber }.distinct().size.coerceAtLeast(1),
                        resumeLabel = if (episodes.isNotEmpty()) "Play S${episodes.first().seasonNumber} E${episodes.first().episodeNumber}" else "Play",
                        episodes = episodes,
                        tmdbMediaType = if (isShow) "tv" else "movie",
                        posterUrl = posterUrl,
                        backdropUrl = backdropUrl,
                        localUri = streamUrl,
                        fileName = title,
                        sourceType = "PLEX",
                        streamHeaders = mapOf("X-Plex-Token" to token)
                    )
                )
            }
        }
        return results
    }

    private fun fetchPlexEpisodes(
        baseUrl: String,
        ratingKey: String,
        headers: Map<String, String>,
        encodedToken: String
    ): List<EpisodeItem> = runCatching {
        val raw = httpRequest("$baseUrl/library/metadata/$ratingKey/allLeaves", "GET", headers)
        val arr = JSONObject(raw).optJSONObject("MediaContainer")?.optJSONArray("Metadata") ?: return emptyList()
        buildList {
            for (i in 0 until minOf(arr.length(), 80)) {
                val ep = arr.optJSONObject(i) ?: continue
                val epKey = ep.optString("ratingKey")
                val partKey = ep.optJSONArray("Media")?.optJSONObject(0)
                    ?.optJSONArray("Part")?.optJSONObject(0)?.optString("key").orEmpty()
                if (epKey.isBlank() || partKey.isBlank()) continue
                val season = ep.optInt("parentIndex", 1).coerceAtLeast(1)
                val num = ep.optInt("index", i + 1).coerceAtLeast(1)
                val dur = (ep.optLong("duration", 0L) / 60_000L).toInt().coerceAtLeast(1)
                val thumb = ep.optString("thumb")
                add(
                    EpisodeItem(
                        id = "plex_ep_$epKey",
                        seasonNumber = season,
                        episodeNumber = num,
                        title = ep.optString("title", "Episode $num"),
                        synopsis = ep.optString("summary", ""),
                        durationMin = dur,
                        accentTop = Color(0xFF332815),
                        accentBottom = Color(0xFF14110B),
                        stillUrl = if (thumb.isNotBlank()) "$baseUrl$thumb?X-Plex-Token=$encodedToken" else null,
                        localUri = "$baseUrl$partKey?X-Plex-Token=$encodedToken"
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun syncWebDav(config: MediaServerConfig): List<MediaTitle> {
        val baseUrl = normalizeHttpUrl(config.url).trimEnd('/') + "/"
        val headers = mutableMapOf("Depth" to "1")
        val streamHeaders = mutableMapOf<String, String>()
        if (config.username.isNotBlank() || config.password.isNotBlank()) {
            val encoded = Base64.encodeToString("${config.username}:${config.password}".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            headers["Authorization"] = "Basic $encoded"
            streamHeaders["Authorization"] = "Basic $encoded"
        }

        val xml = httpRequest(baseUrl, "PROPFIND", headers)
        val hrefs = extractWebDavHrefs(xml, baseUrl)
        val videoFiles = mutableListOf<Pair<String, String>>()
        val subDirs = mutableListOf<String>()

        hrefs.forEach { fullUrl ->
            val decoded = runCatching { URLDecoder.decode(fullUrl, "UTF-8") }.getOrDefault(fullUrl)
            val fileName = decoded.trimEnd('/').substringAfterLast('/')
            val ext = fileName.substringAfterLast('.', "").lowercase()
            if (ext in VIDEO_EXTENSIONS) {
                videoFiles.add(fileName to fullUrl)
            } else if (fullUrl.endsWith("/") && fullUrl != baseUrl && subDirs.size < 12) {
                subDirs.add(fullUrl)
            }
        }

        // Shallow 1-level recursion for show/movie folders
        subDirs.forEach { dirUrl ->
            runCatching {
                val subXml = httpRequest(dirUrl, "PROPFIND", headers)
                extractWebDavHrefs(subXml, dirUrl).forEach { childUrl ->
                    val decoded = runCatching { URLDecoder.decode(childUrl, "UTF-8") }.getOrDefault(childUrl)
                    val fileName = decoded.trimEnd('/').substringAfterLast('/')
                    val ext = fileName.substringAfterLast('.', "").lowercase()
                    if (ext in VIDEO_EXTENSIONS) {
                        videoFiles.add(fileName to childUrl)
                    }
                }
            }
        }

        return buildTitlesFromFiles(
            serverConfig = config,
            sourceType = "WEBDAV",
            files = videoFiles,
            streamHeaders = streamHeaders
        )
    }

    private fun extractWebDavHrefs(xml: String, baseUrl: String): List<String> {
        val pattern = Pattern.compile("<(?:[a-zA-Z0-9_-]+:)?href[^>]*>([^<]+)</(?:[a-zA-Z0-9_-]+:)?href>", Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(xml)
        val baseParsed = URL(baseUrl)
        val origin = "${baseParsed.protocol}://${baseParsed.host}" + if (baseParsed.port != -1) ":${baseParsed.port}" else ""
        val out = mutableListOf<String>()
        while (matcher.find()) {
            val rawHref = matcher.group(1)?.trim().orEmpty()
            if (rawHref.isBlank()) continue
            val resolved = when {
                rawHref.startsWith("http://", true) || rawHref.startsWith("https://", true) -> rawHref
                rawHref.startsWith("/") -> "$origin$rawHref"
                else -> "${baseUrl.trimEnd('/')}/$rawHref"
            }
            if (resolved.trimEnd('/') != baseUrl.trimEnd('/')) {
                out.add(resolved)
            }
        }
        return out.distinct()
    }

    private fun syncSmb(config: MediaServerConfig): List<MediaTitle> {
        val raw = config.url.trim().removePrefix("smb://").removePrefix("//")
        val segments = raw.split("/").filter { it.isNotBlank() }
        val host = segments.firstOrNull()?.substringBefore(":")
            ?: throw IllegalArgumentException("SMB host is required (e.g. 192.168.1.10 or smb://nas/Movies)")
        val share = config.shareName.trim().ifBlank { segments.getOrNull(1).orEmpty() }
        if (share.isBlank()) throw IllegalArgumentException("SMB share name is required")
        val subPath = if (config.shareName.isNotBlank()) {
            segments.drop(1).joinToString("\\")
        } else {
            segments.drop(2).joinToString("\\")
        }

        val smbClient = SMBClient()
        val videoFiles = mutableListOf<Pair<String, String>>()
        try {
            smbClient.connect(host).use { conn ->
                val auth = if (config.username.isBlank()) {
                    AuthenticationContext.guest()
                } else {
                    AuthenticationContext(config.username, config.password.toCharArray(), "")
                }
                conn.authenticate(auth).use { session ->
                    val disk = session.connectShare(share) as? DiskShare
                        ?: throw IllegalStateException("Could not mount SMB share '$share'")
                    disk.use { d ->
                        collectSmbVideos(
                            disk = d,
                            host = host,
                            share = share,
                            dirPath = subPath,
                            username = config.username,
                            password = config.password,
                            depth = 0,
                            out = videoFiles
                        )
                    }
                }
            }
        } finally {
            runCatching { smbClient.close() }
        }

        return buildTitlesFromFiles(
            serverConfig = config,
            sourceType = "SMB",
            files = videoFiles,
            streamHeaders = emptyMap()
        )
    }

    private fun collectSmbVideos(
        disk: DiskShare,
        host: String,
        share: String,
        dirPath: String,
        username: String,
        password: String,
        depth: Int,
        out: MutableList<Pair<String, String>>
    ) {
        if (depth > 2 || out.size >= 120) return
        val entries = runCatching { disk.list(dirPath) }.getOrDefault(emptyList())
        for (entry in entries) {
            val name = entry.fileName ?: continue
            if (name == "." || name == "..") continue
            val fullPath = if (dirPath.isBlank()) name else "$dirPath\\$name"
            val isDir = (entry.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L
            if (isDir) {
                collectSmbVideos(disk, host, share, fullPath, username, password, depth + 1, out)
            } else {
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext in VIDEO_EXTENSIONS) {
                    val proxyUrl = SmbHttpBridge.register(
                        SmbStreamTarget(
                            host = host,
                            share = share,
                            path = fullPath,
                            username = username,
                            password = password
                        )
                    )
                    out.add(name to proxyUrl)
                }
            }
        }
    }

    private fun buildTitlesFromFiles(
        serverConfig: MediaServerConfig,
        sourceType: String,
        files: List<Pair<String, String>>,
        streamHeaders: Map<String, String>
    ): List<MediaTitle> {
        val movies = mutableListOf<MediaTitle>()
        val tvGroups = linkedMapOf<String, MutableList<Triple<ParsedMediaFile, String, String>>>()

        files.forEach { (fileName, url) ->
            val parsed = FilenameParser.parse(fileName)
            if (parsed.isTvShow) {
                tvGroups.getOrPut(parsed.cleanTitle.lowercase()) { mutableListOf() }
                    .add(Triple(parsed, fileName, url))
            } else {
                val id = "${sourceType.lowercase()}_${serverConfig.id}_${fileName.hashCode().toUInt().toString(16)}"
                movies.add(
                    MediaTitle(
                        id = id,
                        title = parsed.cleanTitle,
                        eyebrow = serverConfig.name.uppercase(),
                        category = "Movie",
                        genre = sourceType,
                        rating = "NR",
                        year = parsed.year ?: 0,
                        runtimeLabel = parsed.detectedBadges.firstOrNull().orEmpty(),
                        synopsis = "Streaming from ${serverConfig.name} ($sourceType).",
                        heroTint = Color(0xFF1A222D),
                        artPrimary = Color(0xFF233042),
                        artSecondary = Color(0xFF0E141C),
                        artHighlight = Color(0xFF64D2FF),
                        resumeLabel = "Play",
                        badges = parsed.detectedBadges,
                        tmdbMediaType = "movie",
                        localUri = url,
                        fileName = fileName,
                        sourceType = sourceType,
                        streamHeaders = streamHeaders
                    )
                )
            }
        }

        val shows = tvGroups.map { (key, list) ->
            val sorted = list.sortedWith(compareBy({ it.first.seasonNumber ?: 1 }, { it.first.episodeNumber ?: 1 }))
            val first = sorted.first().first
            val episodes = sorted.mapIndexed { idx, (parsed, fName, url) ->
                val sNum = parsed.seasonNumber ?: 1
                val eNum = parsed.episodeNumber ?: (idx + 1)
                EpisodeItem(
                    id = "${sourceType.lowercase()}_ep_${key.hashCode().toUInt().toString(16)}_s${sNum}e${eNum}",
                    seasonNumber = sNum,
                    episodeNumber = eNum,
                    title = "Episode $eNum",
                    synopsis = fName,
                    durationMin = 45,
                    accentTop = Color(0xFF233042),
                    accentBottom = Color(0xFF0E141C),
                    localUri = url
                )
            }
            MediaTitle(
                id = "${sourceType.lowercase()}_show_${serverConfig.id}_${key.hashCode().toUInt().toString(16)}",
                title = first.cleanTitle,
                eyebrow = serverConfig.name.uppercase(),
                category = "TV Show",
                genre = sourceType,
                rating = "NR",
                year = first.year ?: 0,
                runtimeLabel = "${episodes.size} Episodes",
                synopsis = "Streaming from ${serverConfig.name} ($sourceType).",
                heroTint = Color(0xFF1A222D),
                artPrimary = Color(0xFF233042),
                artSecondary = Color(0xFF0E141C),
                artHighlight = Color(0xFF64D2FF),
                seasonsCount = episodes.map { it.seasonNumber }.distinct().size.coerceAtLeast(1),
                resumeLabel = "Play S${episodes.first().seasonNumber} E${episodes.first().episodeNumber}",
                badges = first.detectedBadges,
                episodes = episodes,
                tmdbMediaType = "tv",
                localUri = episodes.firstOrNull()?.localUri,
                fileName = sorted.first().second,
                sourceType = sourceType,
                streamHeaders = streamHeaders
            )
        }

        return (shows + movies).distinctBy { it.id }
    }

    private fun normalizeHttpUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }

    private fun httpRequest(
        url: String,
        method: String,
        headers: Map<String, String> = emptyMap(),
        body: String? = null
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from $url")
            }
            text
        } finally {
            conn.disconnect()
        }
    }
}
