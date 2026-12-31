package com.appletv.clone.data

import android.util.Log
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

/**
 * Zero-key public metadata provider backed by Cinemeta (v3-cinemeta.strem.io).
 * Supplies posters, backdrops, transparent ClearLogos, IMDb ratings, cast & crew,
 * trailers, and episode stills/synopses automatically when no TMDB key is configured
 * or when TMDB is unreachable.
 */
object CinemetaRepository {
    private const val BASE_URL = "https://v3-cinemeta.strem.io"

    private val palettes = listOf(
        Triple(Color(0xFF1A2838), Color(0xFF0A111A), Color(0xFF3E6B94)),
        Triple(Color(0xFF2B1D2E), Color(0xFF120A14), Color(0xFF7B4A82)),
        Triple(Color(0xFF2C2218), Color(0xFF120D09), Color(0xFF8C6239)),
        Triple(Color(0xFF172B24), Color(0xFF091410), Color(0xFF3B7A62)),
        Triple(Color(0xFF2E1A1E), Color(0xFF14090B), Color(0xFF8C3B4A)),
        Triple(Color(0xFF1E2233), Color(0xFF0B0D16), Color(0xFF4C5B8F))
    )

    private fun paletteFor(seed: Int): Triple<Color, Color, Color> =
        palettes[abs(seed) % palettes.size]

    private fun getJson(urlStr: String): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "AppleTVCompose/1.0")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Cinemeta HTTP $code")
            }
            return JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun encodePathSegment(raw: String): String =
        URLEncoder.encode(raw.trim(), "UTF-8").replace("+", "%20")

    private fun parseYear(releaseInfo: String?): Int? {
        if (releaseInfo.isNullOrBlank()) return null
        return Regex("""(19\d{2}|20[0-3]\d)""").find(releaseInfo)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun pickBestMeta(metas: JSONArray?, query: String, year: Int?): JSONObject? {
        if (metas == null || metas.length() == 0) return null
        val normQuery = query.trim().lowercase()
        var bestObj: JSONObject? = null
        var bestScore = Int.MIN_VALUE

        val limit = minOf(metas.length(), 12)
        for (i in 0 until limit) {
            val obj = metas.optJSONObject(i) ?: continue
            val id = obj.optString("imdb_id").ifBlank { obj.optString("id") }
            if (!id.startsWith("tt")) continue
            val name = obj.optString("name").trim()
            if (name.isBlank()) continue
            val normName = name.lowercase()
            val itemYear = parseYear(obj.optString("releaseInfo"))

            var score = 0
            when {
                normName == normQuery -> score += 100
                normName.startsWith(normQuery) -> score += 50
                normName.contains(normQuery) -> score += 20
            }
            if (year != null && itemYear != null) {
                val diff = abs(itemYear - year)
                score += when {
                    diff == 0 -> 80
                    diff == 1 -> 40
                    else -> -10
                }
            }
            // Prefer earlier search rank as tiebreaker
            score += (limit - i)
            if (score > bestScore) {
                bestScore = score
                bestObj = obj
            }
        }
        return bestObj
    }

    /**
     * Matches a parsed local/Drive filename to Cinemeta and fetches full metadata
     * (poster, backdrop, ClearLogo, IMDb rating, cast, trailers, and episodes).
     */
    suspend fun matchFilename(
        cleanTitle: String,
        isTvShow: Boolean,
        year: Int?
    ): Result<MediaTitle?> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = cleanTitle.trim()
            if (trimmed.length < 2) return@runCatching null
            val type = if (isTvShow) "series" else "movie"
            val encoded = encodePathSegment(trimmed)
            val searchJson = getJson("$BASE_URL/catalog/$type/top/search=$encoded.json")
            val best = pickBestMeta(searchJson.optJSONArray("metas"), trimmed, year)
                ?: return@runCatching null
            val imdbId = best.optString("imdb_id").ifBlank { best.optString("id") }
            if (!imdbId.startsWith("tt")) return@runCatching null

            val metaJson = runCatching {
                getJson("$BASE_URL/meta/$type/$imdbId.json").optJSONObject("meta")
            }.getOrNull() ?: best

            parseMetaToMediaTitle(metaJson, isTvShow, imdbId)
        }.onFailure { Log.w("CinemetaRepo", "matchFilename($cleanTitle) failed: ${it.message}") }
    }

    /**
     * Enriches an existing MediaTitle (local, Drive, Watchlist, or catalog) with full
     * Cinemeta details: poster, backdrop, ClearLogo, IMDb rating, cast, trailers, and episodes.
     */
    suspend fun fetchTitleDetails(base: MediaTitle): Result<MediaTitle> = withContext(Dispatchers.IO) {
        runCatching {
            val isTv = !base.category.equals("Movie", ignoreCase = true)
            val type = if (isTv) "series" else "movie"

            val resolvedImdbId = base.imdbId?.takeIf { it.startsWith("tt") } ?: run {
                val clean = FilenameParser.parse(base.fileName ?: base.title).cleanTitle.ifBlank { base.title }
                val encoded = encodePathSegment(clean)
                val searchJson = getJson("$BASE_URL/catalog/$type/top/search=$encoded.json")
                val best = pickBestMeta(searchJson.optJSONArray("metas"), clean, base.year)
                best?.optString("imdb_id")?.ifBlank { best.optString("id") }?.takeIf { it.startsWith("tt") }
            } ?: return@runCatching base

            val meta = getJson("$BASE_URL/meta/$type/$resolvedImdbId.json").optJSONObject("meta")
                ?: return@runCatching base
            val rich = parseMetaToMediaTitle(meta, isTv, resolvedImdbId)

            val mergedEpisodes = if (base.localUri != null && base.episodes.isNotEmpty()) {
                val bySeasonEp = rich.episodes.associateBy { it.seasonNumber to it.episodeNumber }
                base.episodes.map { localEp ->
                    val metaEp = bySeasonEp[localEp.seasonNumber to localEp.episodeNumber]
                    if (metaEp != null) {
                        localEp.copy(
                            title = metaEp.title.ifBlank { localEp.title },
                            synopsis = metaEp.synopsis.ifBlank { localEp.synopsis },
                            stillUrl = metaEp.stillUrl ?: rich.backdropUrl ?: localEp.stillUrl,
                            releaseDate = metaEp.releaseDate.ifBlank { localEp.releaseDate }
                        )
                    } else {
                        localEp.copy(stillUrl = localEp.stillUrl ?: rich.backdropUrl)
                    }
                }
            } else {
                rich.episodes.ifEmpty { base.episodes }
            }

            val resolvedSynopsis = rich.synopsis
                .takeIf { it.isNotBlank() && !it.equals("Plot unknown.", ignoreCase = true) }
                ?: base.synopsis

            val resolvedRating = rich.rating
                .takeIf { it.isNotBlank() && it != "NR" }
                ?: base.rating

            base.copy(
                title = if (base.title.matches(Regex(""".+\s+(19\d{2}|20[0-3]\d)$"""))) rich.title else base.title,
                genre = rich.genre.ifBlank { base.genre },
                rating = resolvedRating,
                runtimeLabel = if (base.localUri != null && base.runtimeLabel.isNotBlank()) base.runtimeLabel else rich.runtimeLabel.ifBlank { base.runtimeLabel },
                synopsis = resolvedSynopsis,
                seasonsCount = maxOf(base.seasonsCount, rich.seasonsCount),
                regionOfOrigin = rich.regionOfOrigin.ifBlank { base.regionOfOrigin },
                posterUrl = rich.posterUrl ?: base.posterUrl,
                backdropUrl = rich.backdropUrl ?: base.backdropUrl,
                logoUrl = rich.logoUrl ?: base.logoUrl,
                castAndCrew = rich.castAndCrew.ifEmpty { base.castAndCrew },
                trailers = rich.trailers.ifEmpty { base.trailers },
                episodes = mergedEpisodes,
                imdbId = resolvedImdbId
            )
        }
    }

    suspend fun searchMulti(query: String): Result<List<MediaTitle>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@runCatching emptyList()
            val encoded = encodePathSegment(trimmed)
            val out = mutableListOf<MediaTitle>()
            listOf("series" to true, "movie" to false).forEach { (type, isTv) ->
                runCatching {
                    val metas = getJson("$BASE_URL/catalog/$type/top/search=$encoded.json").optJSONArray("metas")
                    if (metas != null) {
                        for (i in 0 until minOf(metas.length(), 8)) {
                            val obj = metas.optJSONObject(i) ?: continue
                            val imdbId = obj.optString("imdb_id").ifBlank { obj.optString("id") }
                            if (!imdbId.startsWith("tt")) continue
                            out.add(parseMetaToMediaTitle(obj, isTv, imdbId))
                        }
                    }
                }
            }
            out.distinctBy { it.imdbId ?: it.id }.take(16)
        }
    }

    private fun parseMetaToMediaTitle(meta: JSONObject, isTvShow: Boolean, imdbId: String): MediaTitle {
        val name = meta.optString("name").ifBlank { "Untitled" }
        val year = parseYear(meta.optString("releaseInfo")) ?: 2025
        val pal = paletteFor(imdbId.hashCode())

        val genresArr = meta.optJSONArray("genres")
        val primaryGenre = if (genresArr != null && genresArr.length() > 0) {
            genresArr.optString(0).ifBlank { if (isTvShow) "Drama" else "Movie" }
        } else {
            if (isTvShow) "Drama" else "Movie"
        }

        val imdbRatingRaw = meta.optString("imdbRating").trim()
        val ratingLabel = if (imdbRatingRaw.isNotBlank() && imdbRatingRaw != "0" && imdbRatingRaw != "N/A") {
            "IMDb $imdbRatingRaw"
        } else {
            "NR"
        }

        val rawPoster = meta.optString("poster").takeIf { it.startsWith("http") }
        // Upgrade Metahub small posters to medium for crisp 2x/3x mobile cards
        val posterUrl = rawPoster?.replace("/poster/small/", "/poster/medium/")
        val backdropUrl = meta.optString("background").takeIf { it.startsWith("http") }
        val logoUrl = meta.optString("logo").takeIf { it.startsWith("http") }

        val rawDescription = meta.optString("description").trim()
        val synopsis = if (rawDescription.isNotBlank() && !rawDescription.equals("Plot unknown.", ignoreCase = true)) {
            rawDescription
        } else {
            ""
        }

        val country = meta.optString("country").split(",").firstOrNull()?.trim().orEmpty()
        val runtime = meta.optString("runtime").trim()

        // Cast & Crew
        val castList = buildList {
            val castArr = meta.optJSONArray("cast")
            if (castArr != null) {
                for (i in 0 until minOf(castArr.length(), 10)) {
                    val personName = castArr.optString(i).trim()
                    if (personName.isBlank()) continue
                    val cPal = paletteFor(personName.hashCode())
                    add(
                        CastMember(
                            id = "cm_cast_${abs(personName.hashCode())}",
                            name = personName,
                            role = "Cast",
                            accentColor = cPal.third,
                            profileUrl = null
                        )
                    )
                }
            }
            val directors = meta.optJSONArray("director")
            if (directors != null) {
                for (i in 0 until minOf(directors.length(), 2)) {
                    val dName = directors.optString(i).trim()
                    if (dName.isBlank()) continue
                    val cPal = paletteFor(dName.hashCode())
                    add(
                        CastMember(
                            id = "cm_dir_${abs(dName.hashCode())}",
                            name = dName,
                            role = "Director",
                            accentColor = cPal.third,
                            profileUrl = null
                        )
                    )
                }
            }
            val writers = meta.optJSONArray("writer")
            if (writers != null) {
                for (i in 0 until minOf(writers.length(), 2)) {
                    val wName = writers.optString(i).trim()
                    if (wName.isBlank()) continue
                    val cPal = paletteFor(wName.hashCode())
                    add(
                        CastMember(
                            id = "cm_wri_${abs(wName.hashCode())}",
                            name = wName,
                            role = "Writer",
                            accentColor = cPal.third,
                            profileUrl = null
                        )
                    )
                }
            }
        }

        // Trailers (YouTube keys)
        val trailersArr = meta.optJSONArray("trailers")
        val trailers = buildList {
            if (trailersArr != null) {
                for (i in 0 until minOf(trailersArr.length(), 4)) {
                    val t = trailersArr.optJSONObject(i) ?: continue
                    val ytKey = t.optString("source").trim()
                    if (ytKey.isBlank()) continue
                    val typeLabel = t.optString("type").ifBlank { "Trailer" }
                    val tPal = paletteFor(ytKey.hashCode())
                    add(
                        ExtraClip(
                            id = "yt_$ytKey",
                            title = "$name — $typeLabel",
                            durationLabel = typeLabel,
                            isBonus = false,
                            accentTop = tPal.first,
                            accentBottom = tPal.second,
                            youtubeKey = ytKey
                        )
                    )
                }
            }
        }

        // Episodes (for series)
        val videosArr = meta.optJSONArray("videos")
        var maxSeason = 1
        val episodes = buildList {
            if (isTvShow && videosArr != null) {
                for (i in 0 until videosArr.length()) {
                    val v = videosArr.optJSONObject(i) ?: continue
                    val sNum = v.optInt("season", 1)
                    if (sNum <= 0) continue // Skip season 0 specials in main episode list
                    val eNum = v.optInt("episode", v.optInt("number", 0))
                    if (eNum <= 0) continue
                    if (sNum > maxSeason) maxSeason = sNum
                    val epTitle = v.optString("name").ifBlank { v.optString("title").ifBlank { "Episode $eNum" } }
                    val epOverview = v.optString("overview").ifBlank { v.optString("description") }
                    val epThumb = v.optString("thumbnail").takeIf { it.startsWith("http") }
                    val epDate = v.optString("released").ifBlank { v.optString("firstAired") }.take(10)
                    val epPal = paletteFor(imdbId.hashCode() + sNum * 100 + eNum)
                    add(
                        EpisodeItem(
                            id = "cm_${imdbId}_s${sNum}_e${eNum}",
                            seasonNumber = sNum,
                            episodeNumber = eNum,
                            title = epTitle,
                            synopsis = epOverview,
                            durationMin = runtime.filter { it.isDigit() }.toIntOrNull()?.coerceIn(15, 180) ?: 45,
                            progress = 0f,
                            releaseDate = epDate,
                            accentTop = epPal.first,
                            accentBottom = epPal.second,
                            stillUrl = epThumb
                        )
                    )
                }
            }
        }.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))

        val runtimeLabel = if (isTvShow) {
            val seasonStr = "$maxSeason Season${if (maxSeason > 1) "s" else ""}"
            if (runtime.isNotBlank()) "$seasonStr · $runtime" else seasonStr
        } else {
            runtime.ifBlank { "Movie" }
        }

        return MediaTitle(
            id = "cm_${if (isTvShow) "tv" else "movie"}_$imdbId",
            title = name,
            category = if (isTvShow) "TV Show" else "Movie",
            genre = primaryGenre,
            rating = ratingLabel,
            year = year,
            runtimeLabel = runtimeLabel,
            synopsis = synopsis,
            heroTint = pal.first,
            artPrimary = pal.first,
            artSecondary = pal.second,
            artHighlight = pal.third,
            seasonsCount = maxSeason,
            regionOfOrigin = country.ifBlank { "United States" },
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            logoUrl = logoUrl,
            castAndCrew = castList,
            trailers = trailers,
            episodes = episodes,
            imdbId = imdbId
        )
    }
}
