package com.appletv.clone.data

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

data class LetterboxdCsvEntry(
    val name: String,
    val year: Int?,
    val letterboxdUri: String,
    val rating: String? = null,
    val watchedDate: String? = null,
    val sourceFile: String = "watchlist.csv"
)

object LetterboxdImportRepository {
    private const val MAX_ZIP_ENTRIES = 100
    private const val MAX_SINGLE_CSV_BYTES = 5 * 1024 * 1024 // 5 MB
    private const val MAX_TOTAL_BYTES = 10 * 1024 * 1024 // 10 MB
    private const val MAX_TMDB_MATCHES = 60
    private val ALLOWED_CSV_NAMES = setOf("watchlist.csv", "watched.csv", "diary.csv")

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        tmdbApiKey: String,
        existingCache: List<MediaTitle>,
        onProgress: (String) -> Unit
    ): Result<List<MediaTitle>> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress("Reading Letterboxd export...")
            val rawCsvs = readCsvPayloadsSafely(context, uri)
            if (rawCsvs.isEmpty()) {
                error("No watchlist.csv, watched.csv, or diary.csv found in selected file.")
            }

            // Prefer watchlist.csv first, then diary.csv, then watched.csv
            val prioritized = rawCsvs.sortedBy { (name, _) ->
                when (name) {
                    "watchlist.csv" -> 0
                    "diary.csv" -> 1
                    else -> 2
                }
            }

            val parsedEntries = LinkedHashMap<String, LetterboxdCsvEntry>()
            for ((fileName, csvText) in prioritized) {
                ensureActive()
                val entries = parseRfc4180LetterboxdCsv(csvText, fileName)
                for (e in entries) {
                    val dedupeKey = e.letterboxdUri.ifBlank { "${e.name.lowercase()}|${e.year ?: 0}" }
                    if (!parsedEntries.containsKey(dedupeKey)) {
                        parsedEntries[dedupeKey] = e
                    }
                }
            }

            val allEntries = parsedEntries.values.toList()
            if (allEntries.isEmpty()) {
                error("Selected CSV contained 0 valid film rows.")
            }

            onProgress("Parsed ${allEntries.size} films. Matching metadata...")
            val existingByKey = existingCache.associateBy {
                "${it.title.lowercase()}|${it.year}"
            }

            val toProcess = allEntries.take(MAX_TMDB_MATCHES)
            val semaphore = Semaphore(4)
            var matchedCount = 0

            val results = coroutineScope {
                toProcess.mapIndexed { idx, entry ->
                    async(Dispatchers.IO) {
                        ensureActive()
                        val cacheKey = "${entry.name.lowercase()}|${entry.year ?: 0}"
                        existingByKey[cacheKey]?.let { cached ->
                            return@async cached
                        }

                        semaphore.withPermit {
                            ensureActive()
                            if (tmdbApiKey.isNotBlank()) {
                                delay(90L + (idx % 3) * 35L)
                            }
                            val matched = if (tmdbApiKey.isNotBlank()) {
                                TmdbRepository.matchFilenameToTmdb(
                                    apiKey = tmdbApiKey,
                                    cleanTitle = entry.name,
                                    year = entry.year,
                                    isTvShow = false
                                ).getOrNull()
                            } else null

                            matchedCount++
                            if (matchedCount % 5 == 0 || matchedCount == toProcess.size) {
                                onProgress("Matched $matchedCount / ${toProcess.size} Letterboxd films...")
                            }

                            val stableId = matched?.id ?: "lb_import_${entry.name.lowercase().hashCode()}_${entry.year ?: 0}"
                            val ratingText = entry.rating?.takeIf { it.isNotBlank() }?.let { "★ $it" }
                            if (matched != null) {
                                matched.copy(
                                    id = stableId,
                                    eyebrow = "LETTERBOXD",
                                    letterboxdRating = ratingText ?: matched.letterboxdRating,
                                    letterboxdWatchedDate = entry.watchedDate ?: matched.letterboxdWatchedDate,
                                    sourceType = "LETTERBOXD"
                                )
                            } else {
                                val pal = paletteForSeed(entry.name.hashCode())
                                MediaTitle(
                                    id = stableId,
                                    title = entry.name,
                                    eyebrow = "LETTERBOXD",
                                    category = "Movie",
                                    genre = "Letterboxd Import",
                                    rating = ratingText ?: "Letterboxd",
                                    year = entry.year ?: 2025,
                                    runtimeLabel = entry.year?.toString() ?: "Film",
                                    synopsis = "Imported from Letterboxd (${entry.sourceFile}). Add a TMDB key for full artwork and cast.",
                                    heroTint = pal.first,
                                    artPrimary = pal.first,
                                    artSecondary = pal.second,
                                    artHighlight = pal.third,
                                    resumeLabel = "View Details",
                                    badges = listOf("Letterboxd"),
                                    letterboxdRating = ratingText,
                                    letterboxdWatchedDate = entry.watchedDate,
                                    sourceType = "LETTERBOXD"
                                )
                            }
                        }
                    }
                }.awaitAll()
            }

            results.distinctBy { it.tmdbId?.let { id -> "tmdb:$id" } ?: "${it.title.lowercase()}|${it.year}" }
        }
    }

    private fun readCsvPayloadsSafely(context: Context, uri: Uri): List<Pair<String, String>> {
        val rawStream = context.contentResolver.openInputStream(uri)
            ?: error("Unable to open selected file.")
        rawStream.use { input ->
            val buffered = BufferedInputStream(input, 8192)
            buffered.mark(4)
            val magic = ByteArray(4)
            val readLen = buffered.read(magic)
            buffered.reset()

            val isZip = readLen >= 4 &&
                magic[0] == 0x50.toByte() &&
                magic[1] == 0x4B.toByte() &&
                magic[2] == 0x03.toByte() &&
                magic[3] == 0x04.toByte()

            if (!isZip) {
                val bytes = readBoundedBytes(buffered, MAX_SINGLE_CSV_BYTES)
                return listOf("watchlist.csv" to bytes.toString(Charsets.UTF_8))
            }

            val found = mutableListOf<Pair<String, String>>()
            var entriesSeen = 0
            var totalRead = 0
            ZipInputStream(buffered).use { zis ->
                while (entriesSeen < MAX_ZIP_ENTRIES && totalRead < MAX_TOTAL_BYTES) {
                    val entry = zis.nextEntry ?: break
                    entriesSeen++
                    if (entry.isDirectory) {
                        zis.closeEntry()
                        continue
                    }
                    val normalized = entry.name.replace('\\', '/')
                    if (normalized.startsWith("/") || normalized.contains("..")) {
                        zis.closeEntry()
                        continue
                    }
                    val leaf = normalized.substringAfterLast('/').lowercase()
                    if (leaf in ALLOWED_CSV_NAMES) {
                        val remaining = (MAX_TOTAL_BYTES - totalRead).coerceAtMost(MAX_SINGLE_CSV_BYTES)
                        val bytes = readBoundedBytes(zis, remaining)
                        totalRead += bytes.size
                        found.add(leaf to bytes.toString(Charsets.UTF_8))
                    }
                    zis.closeEntry()
                }
            }
            return found
        }
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            val allowed = (maxBytes - total).coerceAtMost(n)
            if (allowed > 0) {
                out.write(buf, 0, allowed)
                total += allowed
            }
            if (total >= maxBytes) break
        }
        return out.toByteArray()
    }

    /**
     * Strict RFC-4180 CSV parser: handles UTF-8 BOM, quoted fields with commas/newlines,
     * escaped double-quotes (""), and CRLF/LF line endings.
     */
    internal fun parseRfc4180LetterboxdCsv(rawText: String, sourceFile: String): List<LetterboxdCsvEntry> {
        val cleaned = rawText.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val len = cleaned.length

        while (i < len) {
            val ch = cleaned[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < len && cleaned[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString().trim())
                        field.setLength(0)
                    }
                    '\r' -> {
                        currentRow.add(field.toString().trim())
                        field.setLength(0)
                        if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
                        currentRow.clear()
                        if (i + 1 < len && cleaned[i + 1] == '\n') i++
                    }
                    '\n' -> {
                        currentRow.add(field.toString().trim())
                        field.setLength(0)
                        if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString().trim())
            if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
        }

        if (rows.size < 2) return emptyList()
        val headerMap = rows.first().mapIndexed { idx, col -> col.lowercase().trim() to idx }.toMap()
        val nameIdx = headerMap["name"] ?: headerMap["title"] ?: return emptyList()
        val yearIdx = headerMap["year"]
        val uriIdx = headerMap["letterboxd uri"] ?: headerMap["uri"]
        val ratingIdx = headerMap["rating"]
        val watchedDateIdx = headerMap["watched date"] ?: headerMap["date"]

        return rows.drop(1).mapNotNull { row ->
            val name = row.getOrNull(nameIdx)?.trim().orEmpty()
            if (name.isBlank()) return@mapNotNull null
            val year = yearIdx?.let { row.getOrNull(it)?.trim()?.toIntOrNull() }
            val uri = uriIdx?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val rating = ratingIdx?.let { row.getOrNull(it)?.trim()?.takeIf { r -> r.isNotBlank() } }
            val watchedDate = watchedDateIdx?.let { row.getOrNull(it)?.trim()?.takeIf { d -> d.isNotBlank() } }
            LetterboxdCsvEntry(
                name = name,
                year = year,
                letterboxdUri = uri,
                rating = rating,
                watchedDate = watchedDate,
                sourceFile = sourceFile
            )
        }
    }

    private fun paletteForSeed(seed: Int): Triple<Color, Color, Color> {
        val palettes = listOf(
            Triple(Color(0xFF14222E), Color(0xFF0A1016), Color(0xFF00E054)),
            Triple(Color(0xFF211C2E), Color(0xFF0E0B14), Color(0xFFFF8000)),
            Triple(Color(0xFF142621), Color(0xFF0A1412), Color(0xFF40BCF4))
        )
        return palettes[(seed and 0x7FFFFFFF) % palettes.size]
    }
}
