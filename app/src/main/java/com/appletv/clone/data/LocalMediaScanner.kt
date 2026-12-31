package com.appletv.clone.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class ScannedVideoRow(
    val mediaId: Long,
    val contentUri: Uri,
    val displayName: String,
    val relativePath: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val dateModified: Long,
    val parsed: ParsedMediaFile,
    val badges: List<String>
)

object LocalMediaScanner {
    private val palettes = listOf(
        Triple(Color(0xFF1A2838), Color(0xFF0A111A), Color(0xFF3E6B94)),
        Triple(Color(0xFF2B1D2E), Color(0xFF120A14), Color(0xFF7B4A82)),
        Triple(Color(0xFF2C2218), Color(0xFF120D09), Color(0xFF8C6239)),
        Triple(Color(0xFF172B24), Color(0xFF091410), Color(0xFF3B7A62)),
        Triple(Color(0xFF2E1A1E), Color(0xFF14090B), Color(0xFF8C3B4A))
    )

    private fun paletteFor(seed: Int): Triple<Color, Color, Color> =
        palettes[abs(seed) % palettes.size]

    suspend fun scanAndMatch(
        context: Context,
        tmdbApiKey: String,
        onProgress: (String) -> Unit = {}
    ): List<MediaTitle> = withContext(Dispatchers.IO) {
        onProgress("Scanning device videos...")
        val rows = queryMediaStoreVideos(context)
        if (rows.isEmpty()) return@withContext emptyList()

        // Group TV shows by normalized show title; keep movies individual
        val tvGroups = linkedMapOf<String, MutableList<ScannedVideoRow>>()
        val movieRows = mutableListOf<ScannedVideoRow>()

        for (row in rows) {
            if (row.parsed.isTvShow) {
                val key = row.parsed.cleanTitle.lowercase()
                tvGroups.getOrPut(key) { mutableListOf() }.add(row)
            } else {
                movieRows.add(row)
            }
        }

        val results = mutableListOf<MediaTitle>()
        val negativeCache = hashSetOf<String>()
        val totalGroups = tvGroups.size + movieRows.size
        var processed = 0

        // 1. Build TV Show cards (grouped by series -> seasons -> episodes)
        for ((_, epsRows) in tvGroups) {
            processed++
            val first = epsRows.first()
            val showTitle = first.parsed.cleanTitle
            onProgress("Matching $processed/$totalGroups: $showTitle")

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

            val metaEpMap = matched?.episodes.orEmpty().associateBy { it.seasonNumber to it.episodeNumber }
            val episodeItems = sortedEps.map { r ->
                val sNum = r.parsed.seasonNumber ?: 1
                val eNum = r.parsed.episodeNumber ?: 1
                val mins = (r.durationMs / 60000L).toInt().coerceAtLeast(1)
                val metaEp = metaEpMap[sNum to eNum]
                EpisodeItem(
                    id = "local_ep_${r.mediaId}",
                    seasonNumber = sNum,
                    episodeNumber = eNum,
                    title = metaEp?.title?.ifBlank { null } ?: "Episode $eNum",
                    synopsis = metaEp?.synopsis?.ifBlank { null } ?: r.displayName,
                    durationMin = mins,
                    progress = 0f,
                    releaseDate = metaEp?.releaseDate?.ifBlank { null } ?: r.relativePath.trimEnd('/').ifBlank { "On Device" },
                    accentTop = matched?.artPrimary ?: pal.first,
                    accentBottom = matched?.artSecondary ?: pal.second,
                    stillUrl = metaEp?.stillUrl ?: matched?.backdropUrl,
                    localUri = r.contentUri.toString()
                )
            }

            results.add(
                MediaTitle(
                    id = "local_tv_${abs(showTitle.lowercase().hashCode())}",
                    title = matched?.title ?: showTitle,
                    eyebrow = "ON DEVICE · ${episodeItems.size} EPISODE${if (episodeItems.size > 1) "S" else ""}",
                    category = "TV Show",
                    genre = matched?.genre ?: "Local Series",
                    rating = matched?.rating ?: "Local",
                    year = matched?.year ?: (first.parsed.year ?: 2025),
                    runtimeLabel = "$seasonsCount Season${if (seasonsCount > 1) "s" else ""} · ${episodeItems.size} Files",
                    synopsis = matched?.synopsis ?: "Stored on this device (${first.relativePath.ifBlank { "Videos" }}).",
                    heroTint = matched?.heroTint ?: pal.first,
                    artPrimary = matched?.artPrimary ?: pal.first,
                    artSecondary = matched?.artSecondary ?: pal.second,
                    artHighlight = matched?.artHighlight ?: pal.third,
                    seasonsCount = seasonsCount,
                    resumeLabel = "Play S${episodeItems.first().seasonNumber} E${episodeItems.first().episodeNumber}",
                    badges = mergedBadges.ifEmpty { listOf("HD") },
                    episodes = episodeItems,
                    tmdbId = matched?.tmdbId,
                    tmdbMediaType = if (matched?.tmdbId != null) "tv" else null,
                    imdbId = matched?.imdbId,
                    posterUrl = matched?.posterUrl,
                    backdropUrl = matched?.backdropUrl,
                    logoUrl = matched?.logoUrl,
                    castAndCrew = matched?.castAndCrew.orEmpty(),
                    trailers = matched?.trailers.orEmpty(),
                    regionOfOrigin = matched?.regionOfOrigin ?: "United States",
                    localUri = episodeItems.firstOrNull()?.localUri,
                    fileName = first.displayName
                )
            )
        }

        // 2. Build Movie cards
        for (row in movieRows) {
            processed++
            val movieTitle = row.parsed.cleanTitle
            onProgress("Matching $processed/$totalGroups: $movieTitle")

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

            val pal = paletteFor(row.mediaId.toInt())
            val mins = (row.durationMs / 60000L).toInt().coerceAtLeast(1)
            val runtimeStr = if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "${mins}m"

            results.add(
                MediaTitle(
                    id = "local_movie_${row.mediaId}",
                    title = matched?.title ?: movieTitle,
                    eyebrow = "ON DEVICE",
                    category = "Movie",
                    genre = matched?.genre ?: "Local Movie",
                    rating = matched?.rating ?: "Local",
                    year = matched?.year ?: (row.parsed.year ?: 2025),
                    runtimeLabel = runtimeStr,
                    synopsis = matched?.synopsis ?: "Local video file: ${row.displayName}",
                    heroTint = matched?.heroTint ?: pal.first,
                    artPrimary = matched?.artPrimary ?: pal.first,
                    artSecondary = matched?.artSecondary ?: pal.second,
                    artHighlight = matched?.artHighlight ?: pal.third,
                    seasonsCount = 1,
                    resumeLabel = "Play Movie",
                    badges = row.badges.ifEmpty { listOf("HD") },
                    tmdbId = matched?.tmdbId,
                    tmdbMediaType = if (matched?.tmdbId != null) "movie" else null,
                    imdbId = matched?.imdbId,
                    posterUrl = matched?.posterUrl,
                    backdropUrl = matched?.backdropUrl,
                    logoUrl = matched?.logoUrl,
                    castAndCrew = matched?.castAndCrew.orEmpty(),
                    trailers = matched?.trailers.orEmpty(),
                    regionOfOrigin = matched?.regionOfOrigin ?: "United States",
                    localUri = row.contentUri.toString(),
                    fileName = row.displayName
                )
            )
        }

        results
    }

    private fun queryMediaStoreVideos(context: Context): List<ScannedVideoRow> {
        val projection = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        // Skip very short clips (< 2 min) like camera snaps/WhatsApp statuses; skip pending/trashed on API 30+
        val selection = buildString {
            append("${MediaStore.Video.Media.DURATION} >= 120000")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                append(" AND ${MediaStore.MediaColumns.IS_PENDING} = 0")
                append(" AND ${MediaStore.MediaColumns.IS_TRASHED} = 0")
            }
        }
        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
        val out = mutableListOf<ScannedVideoRow>()

        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val wIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val hIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val modIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
            val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
            } else -1

            var count = 0
            while (cursor.moveToNext() && count < 150) {
                val id = cursor.getLong(idIdx)
                val name = cursor.getString(nameIdx).orEmpty()
                if (name.isBlank()) continue
                val relPath = if (relIdx >= 0) cursor.getString(relIdx).orEmpty() else ""
                // Skip screen recordings / camera folders by default
                val lowerPath = relPath.lowercase()
                if (lowerPath.contains("dcim/camera") || lowerPath.contains("screenshots") || lowerPath.contains("screenrecordings")) {
                    continue
                }
                val duration = cursor.getLong(durIdx)
                val width = cursor.getInt(wIdx)
                val height = cursor.getInt(hIdx)
                val size = cursor.getLong(sizeIdx)
                val modified = cursor.getLong(modIdx)
                val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)

                val parsed = FilenameParser.parse(name, relPath)
                val badges = inspectTrackBadges(context, uri, width, height, parsed.detectedBadges)
                out.add(
                    ScannedVideoRow(
                        mediaId = id,
                        contentUri = uri,
                        displayName = name,
                        relativePath = relPath,
                        durationMs = duration,
                        width = width,
                        height = height,
                        sizeBytes = size,
                        dateModified = modified,
                        parsed = parsed,
                        badges = badges
                    )
                )
                count++
            }
        }
        return out
    }

    private fun inspectTrackBadges(
        context: Context,
        uri: Uri,
        width: Int,
        height: Int,
        filenameBadges: List<String>
    ): List<String> {
        val badges = linkedSetOf<String>()
        if (width >= 3600 || height >= 2000) badges.add("4K")
        else if (width >= 1200 || height >= 700) badges.add("HD")

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty().lowercase()
                if (mime.startsWith("video/")) {
                    if (mime.contains("dolby-vision")) {
                        badges.add("Dolby Vision")
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        val transfer = if (fmt.containsKey(MediaFormat.KEY_COLOR_TRANSFER)) {
                            fmt.getInteger(MediaFormat.KEY_COLOR_TRANSFER)
                        } else -1
                        if (transfer == MediaFormat.COLOR_TRANSFER_ST2084 || transfer == MediaFormat.COLOR_TRANSFER_HLG) {
                            badges.add("HDR")
                        }
                    }
                } else if (mime.startsWith("audio/")) {
                    if (mime.contains("eac3-joc")) {
                        badges.add("Dolby Atmos")
                    } else if (mime.contains("ac3") || mime.contains("eac3") || mime.contains("dts")) {
                        val ch = if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        } else 2
                        if (ch >= 6) badges.add("5.1")
                    }
                } else if (mime.startsWith("text/") || mime.contains("subrip") || mime.contains("vtt") || mime.contains("cea-")) {
                    badges.add("CC")
                    badges.add("SDH")
                }
            }
        } catch (_: Throwable) {
            // Gracefully fall back to filename-detected badges
        } finally {
            runCatching { extractor.release() }
        }
        badges.addAll(filenameBadges)
        return badges.toList()
    }
}
