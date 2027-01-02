package com.appletv.clone.data

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class TmdbCatalogBundle(
    val heroTitles: List<MediaTitle>,
    val trendingTitles: List<MediaTitle>,
    val newReleases: List<MediaTitle>,
    val topMovies: List<MediaTitle>
)

object TmdbRepository {
    private const val BASE_URL = "https://api.themoviedb.org/3"
    private const val IMG_POSTER = "https://image.tmdb.org/t/p/w500"
    private const val IMG_BACKDROP = "https://image.tmdb.org/t/p/w1280"
    private const val IMG_STILL = "https://image.tmdb.org/t/p/w500"
    private const val IMG_PROFILE = "https://image.tmdb.org/t/p/w300"
    private const val IMG_LOGO = "https://image.tmdb.org/t/p/w500"

    private val personPhotoCache = ConcurrentHashMap<String, String>()

    suspend fun resolveMissingCastHeadshots(
        apiKey: String,
        members: List<CastMember>
    ): List<CastMember> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || members.isEmpty()) return@withContext members
        var lookupsRemaining = 8
        members.map { member ->
            if (!member.profileUrl.isNullOrBlank()) return@map member
            val normName = member.name.trim().lowercase()
            if (normName.length < 3) return@map member
            val cached = personPhotoCache[normName]
            if (cached != null) {
                return@map if (cached.isNotBlank()) member.copy(profileUrl = cached) else member
            }
            if (lookupsRemaining <= 0) return@map member
            lookupsRemaining--
            val resolvedUrl = runCatching {
                val enc = URLEncoder.encode(member.name.trim(), "UTF-8")
                val json = getJson("/search/person?query=$enc", apiKey)
                val results = json.optJSONArray("results")
                var found = ""
                if (results != null) {
                    for (i in 0 until minOf(results.length(), 3)) {
                        val obj = results.optJSONObject(i) ?: continue
                        val path = obj.optString("profile_path").takeIf { it.isNotBlank() && it != "null" }
                        if (path != null) {
                            found = "$IMG_PROFILE$path"
                            break
                        }
                    }
                }
                found
            }.getOrDefault("")
            personPhotoCache[normName] = resolvedUrl
            if (resolvedUrl.isNotBlank()) member.copy(profileUrl = resolvedUrl) else member
        }
    }

    private val genreMap = mapOf(
        28 to "Action", 12 to "Adventure", 16 to "Animation", 35 to "Comedy",
        80 to "Crime", 99 to "Documentary", 18 to "Drama", 10751 to "Family",
        14 to "Fantasy", 36 to "History", 27 to "Horror", 10402 to "Music",
        9648 to "Mystery", 10749 to "Romance", 878 to "Sci-Fi", 53 to "Thriller",
        10752 to "War", 37 to "Western", 10759 to "Action & Adventure",
        10765 to "Sci-Fi & Fantasy", 10768 to "War & Politics"
    )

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

    private fun isBearerToken(key: String): Boolean {
        val trimmed = key.trim()
        return trimmed.startsWith("eyJ") || trimmed.length > 48
    }

    private fun getJson(endpoint: String, apiKey: String): JSONObject {
        val trimmed = apiKey.trim()
        val bearer = isBearerToken(trimmed)
        val fullUrl = if (bearer) {
            "$BASE_URL$endpoint"
        } else {
            val sep = if (endpoint.contains("?")) "&" else "?"
            "$BASE_URL$endpoint${sep}api_key=${URLEncoder.encode(trimmed, "UTF-8")}"
        }
        val conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 12000
            setRequestProperty("Accept", "application/json")
            if (bearer) {
                setRequestProperty("Authorization", "Bearer $trimmed")
            }
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("TMDB HTTP $code")
            }
            return JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun fetchAppleTvCatalog(apiKey: String): Result<TmdbCatalogBundle> = withContext(Dispatchers.IO) {
        runCatching {
            coroutineScope {
                val tvDeferred = async {
                    getJson("/discover/tv?with_watch_providers=350&watch_region=IN&sort_by=popularity.desc&page=1", apiKey)
                }
                val movieDeferred = async {
                    getJson("/discover/movie?with_watch_providers=350&watch_region=IN&sort_by=popularity.desc&page=1", apiKey)
                }
                val trendingDeferred = async {
                    getJson("/trending/all/week?page=1", apiKey)
                }

                val tvItems = parseResults(tvDeferred.await().optJSONArray("results"), forcedType = "tv")
                val movieItems = parseResults(movieDeferred.await().optJSONArray("results"), forcedType = "movie")
                val trendingRaw = parseResults(trendingDeferred.await().optJSONArray("results"), forcedType = null)

                val hero = (tvItems.take(3) + movieItems.take(2))
                    .filter { !it.backdropUrl.isNullOrBlank() }
                    .ifEmpty { trendingRaw.take(5) }
                    .mapIndexed { idx, item ->
                        item.copy(eyebrow = if (idx == 0) "APPLE TV+ FEATURED" else "NEW ON APPLE TV+")
                    }

                val top10 = trendingRaw.take(10).mapIndexed { idx, item ->
                    item.copy(top10Rank = idx + 1)
                }

                val newRel = (movieItems.take(6) + tvItems.drop(3).take(6)).distinctBy { it.id }

                TmdbCatalogBundle(
                    heroTitles = hero,
                    trendingTitles = top10,
                    newReleases = newRel,
                    topMovies = movieItems.take(12)
                )
            }
        }
    }

    suspend fun searchMulti(apiKey: String, query: String): Result<List<MediaTitle>> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val json = getJson("/search/multi?query=$encoded&include_adult=false&page=1", apiKey)
            parseResults(json.optJSONArray("results"), forcedType = null).take(20)
        }
    }

    suspend fun fetchTitleDetails(apiKey: String, base: MediaTitle): Result<MediaTitle> = withContext(Dispatchers.IO) {
        runCatching {
            val tmdbId = base.tmdbId ?: return@runCatching base
            val mediaType = base.tmdbMediaType ?: if (base.category.equals("Movie", ignoreCase = true)) "movie" else "tv"
            val json = getJson("/$mediaType/$tmdbId?append_to_response=credits,videos,images,external_ids&include_image_language=en,null", apiKey)

            val overview = json.optString("overview").takeIf { it.isNotBlank() } ?: base.synopsis
            val genresArr = json.optJSONArray("genres")
            val genreName = if (genresArr != null && genresArr.length() > 0) {
                genresArr.optJSONObject(0)?.optString("name").orEmpty().ifBlank { base.genre }
            } else base.genre

            val voteAvg = json.optDouble("vote_average", 0.0)
            val ratingLabel = if (voteAvg > 0.0) String.format("TMDB %.1f", voteAvg) else base.rating

            val seasonsCount = if (mediaType == "tv") {
                json.optInt("number_of_seasons", base.seasonsCount).coerceAtLeast(1)
            } else 1

            val runtimeLabel = if (mediaType == "movie") {
                val mins = json.optInt("runtime", 0)
                if (mins > 0) "${mins / 60}h ${mins % 60}m" else base.runtimeLabel
            } else {
                val epRun = json.optJSONArray("episode_run_time")?.optInt(0, 0) ?: 0
                if (epRun > 0) "$seasonsCount Season${if (seasonsCount > 1) "s" else ""} · ${epRun}m"
                else "$seasonsCount Season${if (seasonsCount > 1) "s" else ""}"
            }

            val posterPath = json.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
            val backdropPath = json.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
            val logoUrl = extractBestClearLogo(json.optJSONObject("images")) ?: base.logoUrl

            // Cast & Crew
            val credits = json.optJSONObject("credits")
            val castArr = credits?.optJSONArray("cast")
            val castList = buildList {
                if (castArr != null) {
                    for (i in 0 until minOf(castArr.length(), 10)) {
                        val c = castArr.optJSONObject(i) ?: continue
                        val cid = c.optInt("id", i)
                        val name = c.optString("name")
                        if (name.isBlank()) continue
                        val role = c.optString("character").ifBlank { "Cast" }
                        val prof = c.optString("profile_path").takeIf { it.isNotBlank() && it != "null" }
                        val pal = paletteFor(cid)
                        add(
                            CastMember(
                                id = "tmdb_person_$cid",
                                name = name,
                                role = role,
                                accentColor = pal.third,
                                profileUrl = prof?.let { "$IMG_PROFILE$it" }
                            )
                        )
                    }
                }
            }.ifEmpty { base.castAndCrew }

            // Trailers
            val videosArr = json.optJSONObject("videos")?.optJSONArray("results")
            val trailers = buildList {
                if (videosArr != null) {
                    for (i in 0 until videosArr.length()) {
                        val v = videosArr.optJSONObject(i) ?: continue
                        val site = v.optString("site")
                        val type = v.optString("type")
                        if (!site.equals("YouTube", ignoreCase = true)) continue
                        if (!type.equals("Trailer", ignoreCase = true) && !type.equals("Teaser", ignoreCase = true)) continue
                        val key = v.optString("key")
                        if (key.isBlank()) continue
                        val pal = paletteFor(tmdbId + i)
                        add(
                            ExtraClip(
                                id = "yt_$key",
                                title = v.optString("name").ifBlank { type },
                                durationLabel = type,
                                isBonus = false,
                                accentTop = pal.first,
                                accentBottom = pal.second,
                                youtubeKey = key
                            )
                        )
                        if (size >= 4) break
                    }
                }
            }.ifEmpty { base.trailers }

            // Season 1 episodes for TV
            val episodes = if (mediaType == "tv") {
                runCatching {
                    val s1 = getJson("/tv/$tmdbId/season/1", apiKey)
                    val eps = s1.optJSONArray("episodes")
                    buildList {
                        if (eps != null) {
                            for (i in 0 until minOf(eps.length(), 10)) {
                                val e = eps.optJSONObject(i) ?: continue
                                val epNum = e.optInt("episode_number", i + 1)
                                val still = e.optString("still_path").takeIf { it.isNotBlank() && it != "null" }
                                val pal = paletteFor(tmdbId + epNum)
                                add(
                                    EpisodeItem(
                                        id = "tmdb_${tmdbId}_s1_e$epNum",
                                        seasonNumber = 1,
                                        episodeNumber = epNum,
                                        title = e.optString("name").ifBlank { "Episode $epNum" },
                                        synopsis = e.optString("overview").ifBlank { overview },
                                        durationMin = e.optInt("runtime", 42).coerceAtLeast(15),
                                        progress = 0f,
                                        releaseDate = e.optString("air_date").ifBlank { "" },
                                        accentTop = pal.first,
                                        accentBottom = pal.second,
                                        stillUrl = still?.let { "$IMG_STILL$it" }
                                    )
                                )
                            }
                        }
                    }
                }.getOrDefault(emptyList()).ifEmpty { base.episodes }
            } else emptyList()

            val imdbIdResolved = json.optJSONObject("external_ids")?.optString("imdb_id")?.takeIf { it.isNotBlank() && it != "null" } ?: json.optString("imdb_id").takeIf { it.isNotBlank() && it != "null" } ?: base.imdbId
            val originCountry = json.optJSONArray("origin_country")?.optString(0)?.takeIf { it.isNotBlank() }
                ?: base.regionOfOrigin

            base.copy(
                genre = genreName,
                rating = ratingLabel,
                runtimeLabel = runtimeLabel,
                synopsis = overview,
                seasonsCount = seasonsCount,
                regionOfOrigin = originCountry,
                posterUrl = posterPath?.let { "$IMG_POSTER$it" } ?: base.posterUrl,
                backdropUrl = backdropPath?.let { "$IMG_BACKDROP$it" } ?: base.backdropUrl,
                logoUrl = logoUrl,
                castAndCrew = castList,
                trailers = trailers,
                episodes = if (base.localUri != null && base.episodes.isNotEmpty()) base.episodes else episodes,
                imdbId = imdbIdResolved
            )
        }
    }

    private fun extractBestClearLogo(imagesObj: JSONObject?): String? {
        val logos = imagesObj?.optJSONArray("logos") ?: return null
        var fallbackPng: String? = null
        for (i in 0 until logos.length()) {
            val item = logos.optJSONObject(i) ?: continue
            val path = item.optString("file_path")
            if (path.isBlank() || path.endsWith(".svg", ignoreCase = true)) continue
            val lang = item.optString("iso_639_1")
            if (lang == "en") return "$IMG_LOGO$path"
            if (fallbackPng == null) fallbackPng = "$IMG_LOGO$path"
        }
        return fallbackPng
    }

    suspend fun matchFilenameToTmdb(
        apiKey: String,
        cleanTitle: String,
        isTvShow: Boolean,
        year: Int?
    ): Result<MediaTitle?> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = if (isTvShow) "/search/tv" else "/search/movie"
            val q = URLEncoder.encode(cleanTitle.trim(), "UTF-8")
            val yearParam = if (year != null) {
                if (isTvShow) "&first_air_date_year=$year" else "&year=$year"
            } else ""
            var results = parseResults(
                getJson("$endpoint?query=$q$yearParam&include_adult=false&page=1", apiKey).optJSONArray("results"),
                forcedType = if (isTvShow) "tv" else "movie"
            )
            // Year-less fallback (Nova Video Player pattern)
            if (results.isEmpty() && year != null) {
                results = parseResults(
                    getJson("$endpoint?query=$q&include_adult=false&page=1", apiKey).optJSONArray("results"),
                    forcedType = if (isTvShow) "tv" else "movie"
                )
            }
            val best = results.firstOrNull() ?: return@runCatching null
            // Fetch transparent PNG ClearLogo in one lightweight images call
            val mediaType = if (isTvShow) "tv" else "movie"
            val logoUrl = runCatching {
                val imgJson = getJson("/$mediaType/${best.tmdbId}/images?include_image_language=en,null", apiKey)
                extractBestClearLogo(imgJson)
            }.getOrNull()
            best.copy(logoUrl = logoUrl)
        }
    }

    private fun parseResults(array: JSONArray?, forcedType: String?): List<MediaTitle> {
        if (array == null) return emptyList()
        val list = mutableListOf<MediaTitle>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val mediaType = forcedType ?: obj.optString("media_type")
            if (mediaType != "movie" && mediaType != "tv") continue
            val id = obj.optInt("id", -1)
            if (id <= 0) continue

            val title = if (mediaType == "movie") {
                obj.optString("title").ifBlank { obj.optString("original_title") }
            } else {
                obj.optString("name").ifBlank { obj.optString("original_name") }
            }
            if (title.isBlank()) continue

            val dateStr = if (mediaType == "movie") obj.optString("release_date") else obj.optString("first_air_date")
            val year = dateStr.take(4).toIntOrNull() ?: 2025
            val genreIds = obj.optJSONArray("genre_ids")
            val primaryGenre = if (genreIds != null && genreIds.length() > 0) {
                genreMap[genreIds.optInt(0)] ?: "Drama"
            } else "Drama"

            val voteAvg = obj.optDouble("vote_average", 0.0)
            val ratingText = if (voteAvg > 0.0) String.format("TMDB %.1f", voteAvg) else "TV-MA"
            val posterPath = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
            val backdropPath = obj.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
            val pal = paletteFor(id)

            list.add(
                MediaTitle(
                    id = "tmdb_${mediaType}_$id",
                    title = title,
                    category = if (mediaType == "movie") "Movie" else "TV Show",
                    genre = primaryGenre,
                    rating = ratingText,
                    year = year,
                    runtimeLabel = if (mediaType == "movie") "Feature Film" else "Apple TV+ Series",
                    synopsis = obj.optString("overview").ifBlank { "Explore $title on Apple TV." },
                    heroTint = pal.first,
                    artPrimary = pal.first,
                    artSecondary = pal.second,
                    artHighlight = pal.third,
                    resumeLabel = if (mediaType == "movie") "Play Movie" else "Play First Episode",
                    tmdbId = id,
                    tmdbMediaType = mediaType,
                    posterUrl = posterPath?.let { "$IMG_POSTER$it" },
                    backdropUrl = backdropPath?.let { "$IMG_BACKDROP$it" }
                )
            )
        }
        return list
    }
}
