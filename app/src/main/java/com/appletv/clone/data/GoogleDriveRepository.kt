package com.appletv.clone.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

data class DriveVideoRow(
    val fileId: String,
    val name: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val thumbnailLink: String?,
    val parsed: ParsedMediaFile,
    val badges: List<String>
)

object GoogleDriveRepository {
    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val OAUTH_TOKEN_URL = "https://oauth2.googleapis.com/token"

    private val palettes = listOf(
        Triple(Color(0xFF14283D), Color(0xFF08121E), Color(0xFF4285F4)),
        Triple(Color(0xFF1B2E24), Color(0xFF0A140F), Color(0xFF34A853)),
        Triple(Color(0xFF2E2414), Color(0xFF140F08), Color(0xFFFBBC05)),
        Triple(Color(0xFF2E1719), Color(0xFF140A0B), Color(0xFFEA4335))
    )

    private fun paletteFor(seed: Int): Triple<Color, Color, Color> =
        palettes[abs(seed) % palettes.size]

    fun streamUrlFor(fileId: String): String =
        "$DRIVE_FILES_URL/$fileId?alt=media"

    /**
     * Resolves a usable Bearer access token:
     * 1. If a refresh token + client ID are configured, refreshes automatically via OAuth2 token endpoint.
     * 2. Otherwise falls back to the stored direct access token.
     */
    suspend fun resolveValidAccessToken(context: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val refresh = BackendPreferences.loadDriveRefreshToken(context)
            val clientId = BackendPreferences.loadDriveClientId(context)
            val clientSecret = BackendPreferences.loadDriveClientSecret(context)
            val cachedToken = BackendPreferences.loadDriveAccessToken(context)
            val expiryMs = BackendPreferences.loadDriveTokenExpiryMs(context)

            if (cachedToken.isNotBlank() && (refresh.isBlank() || System.currentTimeMillis() < expiryMs - 60_000L)) {
                return@runCatching cachedToken
            }

            if (refresh.isNotBlank() && clientId.isNotBlank()) {
                val form = buildString {
                    append("client_id=").append(URLEncoder.encode(clientId, "UTF-8"))
                    if (clientSecret.isNotBlank()) {
                        append("&client_secret=").append(URLEncoder.encode(clientSecret, "UTF-8"))
                    }
                    append("&refresh_token=").append(URLEncoder.encode(refresh, "UTF-8"))
                    append("&grant_type=refresh_token")
                }
                val conn = (URL(OAUTH_TOKEN_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 10000
                    readTimeout = 12000
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                }
                val body = try {
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(form) }
                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val txt = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code !in 200..299) throw IllegalStateException("OAuth refresh HTTP $code")
                    txt
                } finally {
                    conn.disconnect()
                }
                val json = JSONObject(body)
                val freshToken = json.optString("access_token")
                val expiresInSec = json.optLong("expires_in", 3500L)
                require(freshToken.isNotBlank()) { "Empty access_token in OAuth refresh response" }
                BackendPreferences.saveDriveAccessToken(
                    context = context,
                    token = freshToken,
                    expiryMs = System.currentTimeMillis() + expiresInSec * 1000L
                )
                return@runCatching freshToken
            }

            if (cachedToken.isNotBlank()) return@runCatching cachedToken
            throw IllegalStateException("No Google Drive access token or refresh token configured")
        }
    }

    suspend fun scanAndMatch(
        context: Context,
        tmdbApiKey: String,
        folderId: String = "",
        onProgress: (String) -> Unit = {}
    ): Result<List<MediaTitle>> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress("Authenticating Google Drive...")
            val token = resolveValidAccessToken(context).getOrThrow()

            onProgress("Listing Drive videos...")
            val rows = listDriveVideos(token, folderId.trim())
            if (rows.isEmpty()) return@runCatching emptyList()

            val tvGroups = linkedMapOf<String, MutableList<DriveVideoRow>>()
            val movieRows = mutableListOf<DriveVideoRow>()

            for (row in rows) {
                if (row.parsed.isTvShow) {
                    tvGroups.getOrPut(row.parsed.cleanTitle.lowercase()) { mutableListOf() }.add(row)
                } else {
                    movieRows.add(row)
                }
            }

            val results = mutableListOf<MediaTitle>()
            val negativeCache = hashSetOf<String>()
            val totalGroups = tvGroups.size + movieRows.size
            var processed = 0

            // 1. TV Shows on Google Drive
            for ((_, epsRows) in tvGroups) {
                processed++
                val first = epsRows.first()
                val showTitle = first.parsed.cleanTitle
                onProgress("Matching Drive $processed/$totalGroups: $showTitle")

                val matched = if (showTitle.length >= 2 && !negativeCache.contains("tv:$showTitle")) {
                    val tmdbHit = if (tmdbApiKey.isNotBlank()) {
                        TmdbRepository.matchFilenameToTmdb(
                            apiKey = tmdbApiKey,
                            cleanTitle = showTitle,
                            isTvShow = true,
                            year = first.parsed.year
                        ).getOrNull()
                    } else null
                    (tmdbHit ?: CinemetaRepository.matchFilename(
                        cleanTitle = showTitle,
                        isTvShow = true,
                        year = first.parsed.year
                    ).getOrNull()).also { if (it == null) negativeCache.add("tv:$showTitle") }
                } else null

                val pal = paletteFor(showTitle.hashCode())
                val sortedEps = epsRows.sortedWith(
                    compareBy({ it.parsed.seasonNumber ?: 1 }, { it.parsed.episodeNumber ?: 1 })
                )
                val seasonsCount = sortedEps.maxOfOrNull { it.parsed.seasonNumber ?: 1 } ?: 1
                val mergedBadges = sortedEps.flatMap { it.badges }.distinct()

                val episodeItems = sortedEps.map { r ->
                    val sNum = r.parsed.seasonNumber ?: 1
                    val eNum = r.parsed.episodeNumber ?: 1
                    val mins = (r.durationMs / 60000L).toInt().coerceAtLeast(1)
                    EpisodeItem(
                        id = "drive_ep_${r.fileId}",
                        seasonNumber = sNum,
                        episodeNumber = eNum,
                        title = "Episode $eNum",
                        synopsis = r.name,
                        durationMin = mins,
                        progress = 0f,
                        releaseDate = "Google Drive",
                        accentTop = matched?.artPrimary ?: pal.first,
                        accentBottom = matched?.artSecondary ?: pal.second,
                        stillUrl = matched?.backdropUrl ?: r.thumbnailLink,
                        localUri = streamUrlFor(r.fileId)
                    )
                }

                results.add(
                    MediaTitle(
                        id = "drive_tv_${abs(showTitle.lowercase().hashCode())}",
                        title = matched?.title ?: showTitle,
                        eyebrow = "GOOGLE DRIVE · ${episodeItems.size} EPISODE${if (episodeItems.size > 1) "S" else ""}",
                        category = "TV Show",
                        genre = matched?.genre ?: "Google Drive Series",
                        rating = matched?.rating ?: "Drive",
                        year = matched?.year ?: (first.parsed.year ?: 2025),
                        runtimeLabel = "$seasonsCount Season${if (seasonsCount > 1) "s" else ""} · ${episodeItems.size} Files",
                        synopsis = matched?.synopsis ?: "Streamed directly from Google Drive (${first.name}).",
                        heroTint = matched?.heroTint ?: pal.first,
                        artPrimary = matched?.artPrimary ?: pal.first,
                        artSecondary = matched?.artSecondary ?: pal.second,
                        artHighlight = matched?.artHighlight ?: pal.third,
                        seasonsCount = seasonsCount,
                        resumeLabel = "Stream S${episodeItems.first().seasonNumber} E${episodeItems.first().episodeNumber}",
                        badges = mergedBadges.ifEmpty { listOf("HD") },
                        episodes = episodeItems,
                        tmdbId = matched?.tmdbId,
                        tmdbMediaType = if (matched?.tmdbId != null) "tv" else null,
                        posterUrl = matched?.posterUrl ?: first.thumbnailLink,
                        backdropUrl = matched?.backdropUrl ?: first.thumbnailLink,
                        logoUrl = matched?.logoUrl,
                        localUri = episodeItems.firstOrNull()?.localUri,
                        fileName = first.name,
                        sourceType = "DRIVE"
                    )
                )
            }

            // 2. Movies on Google Drive
            for (row in movieRows) {
                processed++
                val movieTitle = row.parsed.cleanTitle
                onProgress("Matching Drive $processed/$totalGroups: $movieTitle")

                val matched = if (movieTitle.length >= 2 && !negativeCache.contains("movie:$movieTitle")) {
                    val tmdbHit = if (tmdbApiKey.isNotBlank()) {
                        TmdbRepository.matchFilenameToTmdb(
                            apiKey = tmdbApiKey,
                            cleanTitle = movieTitle,
                            isTvShow = false,
                            year = row.parsed.year
                        ).getOrNull()
                    } else null
                    (tmdbHit ?: CinemetaRepository.matchFilename(
                        cleanTitle = movieTitle,
                        isTvShow = false,
                        year = row.parsed.year
                    ).getOrNull()).also { if (it == null) negativeCache.add("movie:$movieTitle") }
                } else null

                val pal = paletteFor(row.fileId.hashCode())
                val mins = (row.durationMs / 60000L).toInt().coerceAtLeast(1)
                val runtimeStr = if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "${mins}m"

                results.add(
                    MediaTitle(
                        id = "drive_movie_${row.fileId}",
                        title = matched?.title ?: movieTitle,
                        eyebrow = "GOOGLE DRIVE",
                        category = "Movie",
                        genre = matched?.genre ?: "Google Drive Movie",
                        rating = matched?.rating ?: "Drive",
                        year = matched?.year ?: (row.parsed.year ?: 2025),
                        runtimeLabel = runtimeStr,
                        synopsis = matched?.synopsis ?: "Google Drive video: ${row.name}",
                        heroTint = matched?.heroTint ?: pal.first,
                        artPrimary = matched?.artPrimary ?: pal.first,
                        artSecondary = matched?.artSecondary ?: pal.second,
                        artHighlight = matched?.artHighlight ?: pal.third,
                        seasonsCount = 1,
                        resumeLabel = "Stream Movie",
                        badges = row.badges.ifEmpty { listOf("HD") },
                        tmdbId = matched?.tmdbId,
                        tmdbMediaType = if (matched?.tmdbId != null) "movie" else null,
                        posterUrl = matched?.posterUrl ?: row.thumbnailLink,
                        backdropUrl = matched?.backdropUrl ?: row.thumbnailLink,
                        logoUrl = matched?.logoUrl,
                        localUri = streamUrlFor(row.fileId),
                        fileName = row.name,
                        sourceType = "DRIVE"
                    )
                )
            }

            results
        }
    }

    private fun listDriveVideos(accessToken: String, folderId: String): List<DriveVideoRow> {
        val out = mutableListOf<DriveVideoRow>()
        var pageToken: String? = null
        val qParts = mutableListOf("mimeType contains 'video/'", "trashed = false")
        if (folderId.isNotBlank()) {
            qParts.add("'$folderId' in parents")
        }
        val query = URLEncoder.encode(qParts.joinToString(" and "), "UTF-8")
        val fields = URLEncoder.encode(
            "nextPageToken,files(id,name,size,mimeType,thumbnailLink,videoMediaMetadata(width,height,durationMillis))",
            "UTF-8"
        )

        var pages = 0
        do {
            val urlStr = buildString {
                append("$DRIVE_FILES_URL?q=$query&fields=$fields&pageSize=100&orderBy=modifiedTime%20desc&supportsAllDrives=true&includeItemsFromAllDrives=true")
                if (!pageToken.isNullOrBlank()) {
                    append("&pageToken=").append(URLEncoder.encode(pageToken, "UTF-8"))
                }
            }
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 15000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
            }
            val body = try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val txt = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    throw IllegalStateException("Drive API HTTP $code")
                }
                txt
            } finally {
                conn.disconnect()
            }

            val json = JSONObject(body)
            val files = json.optJSONArray("files")
            if (files != null) {
                for (i in 0 until files.length()) {
                    val f = files.optJSONObject(i) ?: continue
                    val id = f.optString("id")
                    val name = f.optString("name")
                    if (id.isBlank() || name.isBlank()) continue
                    val size = f.optString("size").toLongOrNull() ?: 0L
                    val vmm = f.optJSONObject("videoMediaMetadata")
                    val width = vmm?.optInt("width", 0) ?: 0
                    val height = vmm?.optInt("height", 0) ?: 0
                    val durMs = vmm?.optString("durationMillis")?.toLongOrNull() ?: 0L
                    val thumb = f.optString("thumbnailLink").takeIf { it.isNotBlank() && it != "null" }

                    val parsed = FilenameParser.parse(name)
                    val badges = linkedSetOf<String>()
                    if (width >= 3600 || height >= 2000) badges.add("4K")
                    else if (width >= 1200 || height >= 700) badges.add("HD")
                    badges.addAll(parsed.detectedBadges)

                    out.add(
                        DriveVideoRow(
                            fileId = id,
                            name = name,
                            sizeBytes = size,
                            width = width,
                            height = height,
                            durationMs = durMs,
                            thumbnailLink = thumb,
                            parsed = parsed,
                            badges = badges.toList()
                        )
                    )
                }
            }
            pageToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
            pages++
        } while (!pageToken.isNullOrBlank() && pages < 2 && out.size < 200)

        return out
    }

    suspend fun importDocumentUris(
        context: Context,
        uris: List<Uri>,
        tmdbApiKey: String,
        onProgress: (String) -> Unit = {}
    ): Result<List<MediaTitle>> = withContext(Dispatchers.IO) {
        runCatching {
            if (uris.isEmpty()) return@runCatching emptyList()
            val rows = mutableListOf<Pair<Uri, Pair<String, ParsedMediaFile>>>()
            for (uri in uris) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Drive Video"
                runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            c.getString(0)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                    }
                }
                val parsed = FilenameParser.parse(displayName)
                rows.add(uri to (displayName to parsed))
            }

            val tvGroups = linkedMapOf<String, MutableList<Pair<Uri, Pair<String, ParsedMediaFile>>>>()
            val movieRows = mutableListOf<Pair<Uri, Pair<String, ParsedMediaFile>>>()
            for (row in rows) {
                if (row.second.second.isTvShow) {
                    tvGroups.getOrPut(row.second.second.cleanTitle.lowercase()) { mutableListOf() }.add(row)
                } else {
                    movieRows.add(row)
                }
            }

            val results = mutableListOf<MediaTitle>()
            val totalGroups = tvGroups.size + movieRows.size
            var processed = 0

            for ((_, epsRows) in tvGroups) {
                processed++
                val first = epsRows.first()
                val showTitle = first.second.second.cleanTitle
                onProgress("Matching Drive $processed/$totalGroups: $showTitle")
                val matched = if (showTitle.length >= 2) {
                    val tmdbHit = if (tmdbApiKey.isNotBlank()) {
                        TmdbRepository.matchFilenameToTmdb(
                            apiKey = tmdbApiKey,
                            cleanTitle = showTitle,
                            isTvShow = true,
                            year = first.second.second.year
                        ).getOrNull()
                    } else null
                    tmdbHit ?: CinemetaRepository.matchFilename(
                        cleanTitle = showTitle,
                        isTvShow = true,
                        year = first.second.second.year
                    ).getOrNull()
                } else null

                val pal = paletteFor(showTitle.hashCode())
                val sortedEps = epsRows.sortedWith(
                    compareBy({ it.second.second.seasonNumber ?: 1 }, { it.second.second.episodeNumber ?: 1 })
                )
                val seasonsCount = sortedEps.maxOfOrNull { it.second.second.seasonNumber ?: 1 } ?: 1
                val episodeItems = sortedEps.map { (uri, pair) ->
                    val (fname, parsed) = pair
                    val sNum = parsed.seasonNumber ?: 1
                    val eNum = parsed.episodeNumber ?: 1
                    val metaEp = matched?.episodes?.firstOrNull { it.seasonNumber == sNum && it.episodeNumber == eNum }
                    EpisodeItem(
                        id = "drive_saf_${abs(uri.toString().hashCode())}",
                        seasonNumber = sNum,
                        episodeNumber = eNum,
                        title = metaEp?.title?.takeIf { it.isNotBlank() } ?: "Episode $eNum",
                        synopsis = metaEp?.synopsis?.takeIf { it.isNotBlank() } ?: fname,
                        durationMin = metaEp?.durationMin ?: 48,
                        progress = 0f,
                        releaseDate = metaEp?.releaseDate ?: "Google Drive",
                        accentTop = matched?.artPrimary ?: pal.first,
                        accentBottom = matched?.artSecondary ?: pal.second,
                        stillUrl = metaEp?.stillUrl ?: matched?.backdropUrl,
                        localUri = uri.toString()
                    )
                }
                results.add(
                    MediaTitle(
                        id = "drive_tv_${abs(showTitle.lowercase().hashCode())}",
                        title = matched?.title ?: showTitle,
                        eyebrow = "GOOGLE DRIVE · ${episodeItems.size} EPISODE${if (episodeItems.size > 1) "S" else ""}",
                        category = "TV Show",
                        genre = matched?.genre ?: "Google Drive Series",
                        rating = matched?.rating ?: "NR",
                        year = matched?.year ?: (first.second.second.year ?: 2025),
                        runtimeLabel = "$seasonsCount Season${if (seasonsCount > 1) "s" else ""} · ${episodeItems.size} Files",
                        synopsis = matched?.synopsis ?: "Streamed from Google Drive (${first.second.first}).",
                        heroTint = matched?.heroTint ?: pal.first,
                        artPrimary = matched?.artPrimary ?: pal.first,
                        artSecondary = matched?.artSecondary ?: pal.second,
                        artHighlight = matched?.artHighlight ?: pal.third,
                        seasonsCount = seasonsCount,
                        resumeLabel = "Play S${episodeItems.first().seasonNumber} E${episodeItems.first().episodeNumber}",
                        badges = matched?.badges?.ifEmpty { listOf("HD") } ?: listOf("HD"),
                        episodes = episodeItems,
                        cast = matched?.cast.orEmpty(),
                        trailers = matched?.trailers.orEmpty(),
                        tmdbId = matched?.tmdbId,
                        tmdbMediaType = matched?.tmdbMediaType ?: "tv",
                        imdbId = matched?.imdbId,
                        posterUrl = matched?.posterUrl,
                        backdropUrl = matched?.backdropUrl,
                        logoUrl = matched?.logoUrl,
                        localUri = episodeItems.firstOrNull()?.localUri,
                        fileName = first.second.first,
                        sourceType = "DRIVE"
                    )
                )
            }

            for ((uri, pair) in movieRows) {
                processed++
                val (fname, parsed) = pair
                val movieTitle = parsed.cleanTitle
                onProgress("Matching Drive $processed/$totalGroups: $movieTitle")
                val matched = if (movieTitle.length >= 2) {
                    val tmdbHit = if (tmdbApiKey.isNotBlank()) {
                        TmdbRepository.matchFilenameToTmdb(
                            apiKey = tmdbApiKey,
                            cleanTitle = movieTitle,
                            isTvShow = false,
                            year = parsed.year
                        ).getOrNull()
                    } else null
                    tmdbHit ?: CinemetaRepository.matchFilename(
                        cleanTitle = movieTitle,
                        isTvShow = false,
                        year = parsed.year
                    ).getOrNull()
                } else null

                val pal = paletteFor(uri.toString().hashCode())
                results.add(
                    MediaTitle(
                        id = "drive_mov_${abs(uri.toString().hashCode())}",
                        title = matched?.title ?: movieTitle,
                        eyebrow = "GOOGLE DRIVE",
                        category = "Film",
                        genre = matched?.genre ?: "Google Drive Film",
                        rating = matched?.rating ?: "NR",
                        year = matched?.year ?: (parsed.year ?: 2025),
                        runtimeLabel = matched?.runtimeLabel ?: "Google Drive",
                        synopsis = matched?.synopsis ?: "Streamed from Google Drive ($fname).",
                        heroTint = matched?.heroTint ?: pal.first,
                        artPrimary = matched?.artPrimary ?: pal.first,
                        artSecondary = matched?.artSecondary ?: pal.second,
                        artHighlight = matched?.artHighlight ?: pal.third,
                        seasonsCount = 0,
                        resumeLabel = "Play",
                        badges = matched?.badges?.ifEmpty { listOf("HD") } ?: listOf("HD"),
                        cast = matched?.cast.orEmpty(),
                        trailers = matched?.trailers.orEmpty(),
                        tmdbId = matched?.tmdbId,
                        tmdbMediaType = matched?.tmdbMediaType ?: "movie",
                        imdbId = matched?.imdbId,
                        posterUrl = matched?.posterUrl,
                        backdropUrl = matched?.backdropUrl,
                        logoUrl = matched?.logoUrl,
                        localUri = uri.toString(),
                        fileName = fname,
                        sourceType = "DRIVE"
                    )
                )
            }
            results
        }
    }

}
