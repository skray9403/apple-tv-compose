package com.appletv.clone.data

import android.util.Log
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class CriticQuote(
    val publication: String,
    val criticName: String? = null,
    val score: Int? = null,
    val quote: String
)

@Immutable
data class TitleRatingsBundle(
    val imdbScore: String? = null,
    val imdbVotes: String? = null,
    val metascore: Int? = null,
    val rottenTomatoes: Int? = null,
    val letterboxdScore: String? = null,
    val letterboxdVotes: String? = null,
    val awards: String? = null,
    val criticQuotes: List<CriticQuote> = emptyList(),
    val sourceLabel: String = "Cinemeta"
) {
    val hasAnyScore: Boolean
        get() = !imdbScore.isNullOrBlank() || metascore != null || rottenTomatoes != null || !letterboxdScore.isNullOrBlank()
}

/**
 * Multi-source ratings & critic review aggregator (Milestone 1 / v23).
 * - Zero-key baseline: IMDb (Cinemeta) + Metacritic Metascore & critic quotes (JSON-LD / public page)
 * - Optional enrichment: OMDb API key and/or MDBList API key (Rotten Tomatoes, Metascore, Awards)
 * - Fallback reviews: TMDB reviews when critic quotes are unavailable
 */
object RatingsRepository {
    private const val TAG = "RatingsRepo"
    private val cache = ConcurrentHashMap<String, TitleRatingsBundle>()

    fun clearCache() {
        cache.clear()
    }

    suspend fun fetchRatings(
        title: MediaTitle,
        omdbApiKey: String,
        mdblistApiKey: String,
        tmdbApiKey: String
    ): TitleRatingsBundle = withContext(Dispatchers.IO) {
        val cacheKey = "${title.imdbId ?: "${title.title.lowercase().trim()}_${title.year}"}_${omdbApiKey.isNotBlank()}_${mdblistApiKey.isNotBlank()}"
        cache[cacheKey]?.let { return@withContext it }

        val isTv = !title.category.equals("Movie", ignoreCase = true)
        var imdbScore = extractImdbFromLabel(title.rating)
        var imdbVotes: String? = null
        var metascore: Int? = null
        var rottenTomatoes: Int? = null
        var letterboxdScore: String? = null
        var letterboxdVotes: String? = null
        var awards: String? = null
        val quotes = mutableListOf<CriticQuote>()
        val sources = linkedSetOf<String>()
        if (imdbScore != null) sources.add("IMDb")

        val imdbId = title.imdbId?.takeIf { it.startsWith("tt") }

        // 1. Optional OMDb API (IMDb + Metascore + Rotten Tomatoes + Awards)
        if (omdbApiKey.isNotBlank()) {
            runCatching {
                val query = if (imdbId != null) {
                    "i=${URLEncoder.encode(imdbId, "UTF-8")}"
                } else {
                    val clean = FilenameParser.parse(title.fileName ?: title.title).cleanTitle.ifBlank { title.title }
                    "t=${URLEncoder.encode(clean, "UTF-8")}&y=${title.year}"
                }
                val json = httpGetJson("https://www.omdbapi.com/?$query&apikey=${URLEncoder.encode(omdbApiKey.trim(), "UTF-8")}")
                if (json.optString("Response").equals("True", ignoreCase = true)) {
                    val rawImdb = json.optString("imdbRating").trim()
                    if (rawImdb.isNotBlank() && rawImdb != "N/A") {
                        imdbScore = rawImdb
                        sources.add("OMDb")
                    }
                    val rawVotes = json.optString("imdbVotes").trim()
                    if (rawVotes.isNotBlank() && rawVotes != "N/A") {
                        imdbVotes = formatCompactVotes(rawVotes)
                    }
                    val rawMeta = json.optString("Metascore").trim().toIntOrNull()
                    if (rawMeta != null && rawMeta in 1..100) {
                        metascore = rawMeta
                        sources.add("Metacritic")
                    }
                    val ratingsArr = json.optJSONArray("Ratings")
                    if (ratingsArr != null) {
                        for (i in 0 until ratingsArr.length()) {
                            val r = ratingsArr.optJSONObject(i) ?: continue
                            val src = r.optString("Source")
                            val value = r.optString("Value").trim()
                            if (src.contains("Rotten Tomatoes", ignoreCase = true)) {
                                val pct = value.removeSuffix("%").trim().toIntOrNull()
                                if (pct != null && pct in 0..100) {
                                    rottenTomatoes = pct
                                    sources.add("RT")
                                }
                            } else if (metascore == null && src.contains("Metacritic", ignoreCase = true)) {
                                val score = value.substringBefore("/").trim().toIntOrNull()
                                if (score != null && score in 1..100) {
                                    metascore = score
                                    sources.add("Metacritic")
                                }
                            }
                        }
                    }
                    val rawAwards = json.optString("Awards").trim()
                    if (rawAwards.isNotBlank() && rawAwards != "N/A") {
                        awards = rawAwards
                    }
                }
            }.onFailure { Log.w(TAG, "OMDb fetch failed: ${it.message}") }
        }

        // 2. Optional MDBList API (IMDb + Metacritic + Rotten Tomatoes)
        if (mdblistApiKey.isNotBlank() && imdbId != null && (metascore == null || rottenTomatoes == null || imdbScore == null)) {
            runCatching {
                val json = httpGetJson("https://mdblist.com/api/?i=${URLEncoder.encode(imdbId, "UTF-8")}&apikey=${URLEncoder.encode(mdblistApiKey.trim(), "UTF-8")}")
                val ratingsArr = json.optJSONArray("ratings")
                if (ratingsArr != null) {
                    for (i in 0 until ratingsArr.length()) {
                        val r = ratingsArr.optJSONObject(i) ?: continue
                        val src = r.optString("source").lowercase()
                        val value = r.optDouble("value", -1.0)
                        if (value <= 0.0) continue
                        when (src) {
                            "imdb" -> {
                                if (imdbScore == null) imdbScore = String.format(java.util.Locale.US, "%.1f", value)
                                val votes = r.optLong("votes", 0L)
                                if (imdbVotes == null && votes > 0L) imdbVotes = formatCompactLong(votes)
                                sources.add("MDBList")
                            }
                            "metacritic" -> {
                                if (metascore == null) metascore = value.toInt().coerceIn(1, 100)
                                sources.add("Metacritic")
                            }
                            "tomatoes" -> {
                                if (rottenTomatoes == null) rottenTomatoes = value.toInt().coerceIn(0, 100)
                                sources.add("RT")
                            }
                            "letterboxd" -> {
                                if (letterboxdScore == null && value in 0.1..5.0) {
                                    letterboxdScore = String.format(java.util.Locale.US, "%.1f", value)
                                    val votes = r.optLong("votes", 0L)
                                    if (votes > 0L) letterboxdVotes = formatCompactLong(votes)
                                    sources.add("Letterboxd")
                                }
                            }
                        }
                    }
                }
            }.onFailure { Log.w(TAG, "MDBList fetch failed: ${it.message}") }
        }

        // 3. Zero-key Cinemeta IMDb rating + awards fallback
        if ((imdbScore == null || awards == null) && imdbId != null) {
            runCatching {
                val type = if (isTv) "series" else "movie"
                val meta = httpGetJson("https://v3-cinemeta.strem.io/meta/$type/$imdbId.json").optJSONObject("meta")
                if (meta != null) {
                    val rawImdb = meta.optString("imdbRating").trim()
                    if (imdbScore == null && rawImdb.isNotBlank() && rawImdb != "0" && rawImdb != "N/A") {
                        imdbScore = rawImdb
                        sources.add("Cinemeta")
                    }
                    val rawAwards = meta.optString("awards").trim()
                    if (awards == null && rawAwards.isNotBlank() && rawAwards != "N/A") {
                        awards = rawAwards
                    }
                }
            }.onFailure { Log.w(TAG, "Cinemeta ratings fallback failed: ${it.message}") }
        }

        // 4. Zero-key Metacritic JSON-LD scraper for Metascore + Critic Quotes
        if (metascore == null || quotes.isEmpty()) {
            val cleanName = FilenameParser.parse(title.fileName ?: title.title).cleanTitle.ifBlank { title.title }
            val mcResult = fetchMetacriticPage(cleanName, title.year, isTv)
            if (mcResult != null) {
                if (metascore == null && mcResult.first != null) {
                    metascore = mcResult.first
                    sources.add("Metacritic")
                }
                if (quotes.isEmpty() && mcResult.second.isNotEmpty()) {
                    quotes.addAll(mcResult.second)
                }
            }
        }

        // 4b. Zero-key Rotten Tomatoes JSON-LD scraper
        if (rottenTomatoes == null) {
            val cleanName = FilenameParser.parse(title.fileName ?: title.title).cleanTitle.ifBlank { title.title }
            val rtScore = fetchRottenTomatoesScore(cleanName, title.year, isTv)
            if (rtScore != null) {
                rottenTomatoes = rtScore
                sources.add("RT")
            }
        }

        // 4c. Zero-key Letterboxd JSON-LD scraper (movies / TMDB ID redirect + slug fallback)
        if (letterboxdScore == null && !isTv) {
            val cleanName = FilenameParser.parse(title.fileName ?: title.title).cleanTitle.ifBlank { title.title }
            val lbResult = fetchLetterboxdRating(title.tmdbId, cleanName, title.year)
            if (lbResult != null) {
                letterboxdScore = lbResult.first
                letterboxdVotes = lbResult.second
                sources.add("Letterboxd")
            }
        }

        // 5. Fallback critic/audience reviews from TMDB when Metacritic quotes are unavailable
        if (quotes.isEmpty() && tmdbApiKey.isNotBlank() && title.tmdbId != null) {
            val tmdbQuotes = fetchTmdbReviews(tmdbApiKey.trim(), title.tmdbId, isTv)
            if (tmdbQuotes.isNotEmpty()) {
                quotes.addAll(tmdbQuotes)
            }
        }

        val bundle = TitleRatingsBundle(
            imdbScore = imdbScore,
            imdbVotes = imdbVotes,
            metascore = metascore,
            rottenTomatoes = rottenTomatoes,
            letterboxdScore = letterboxdScore,
            letterboxdVotes = letterboxdVotes,
            awards = awards,
            criticQuotes = quotes.distinctBy { "${it.publication}:${it.quote.take(32)}" }.take(5),
            sourceLabel = if (sources.isEmpty()) "Cinemeta" else sources.joinToString(" · ")
        )
        cache[cacheKey] = bundle
        bundle
    }

    private fun extractImdbFromLabel(label: String): String? {
        val m = Regex("""IMDb\s+(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(label)
        return m?.groupValues?.get(1)
    }

    private fun formatCompactVotes(raw: String): String {
        val digits = raw.replace(",", "").trim().toLongOrNull() ?: return raw
        return formatCompactLong(digits)
    }

    private fun formatCompactLong(n: Long): String = when {
        n >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", n / 1_000_000.0)
        n >= 1_000L -> "${n / 1_000L}K"
        else -> n.toString()
    }

    private fun toRtSlug(raw: String): String = raw.lowercase()
        .replace("&", " and ")
        .replace("'", "")
        .replace("\u2019", "")
        .replace(Regex("""[^a-z0-9]+"""), "_")
        .trim('_')

    private fun fetchRottenTomatoesScore(
        titleName: String,
        year: Int,
        isTv: Boolean
    ): Int? {
        val slug = toRtSlug(titleName)
        if (slug.length < 2) return null
        val prefix = if (isTv) "tv" else "m"
        val candidates = buildList {
            add("https://www.rottentomatoes.com/$prefix/$slug")
            if (year > 1900) add("https://www.rottentomatoes.com/$prefix/${slug}_$year")
        }
        val ratingRegex = Regex(""""ratingValue"\s*:\s*"?(\d{1,3})"?""")
        val criticsRegex = Regex(""""criticsScore"\s*:\s*\{[^}]*"score"\s*:\s*"?(\d{1,3})"?""")
        for (urlStr in candidates) {
            val html = runCatching { httpGetText(urlStr, timeoutMs = 7000) }.getOrNull() ?: continue
            if (html.length < 500) continue
            val score = ratingRegex.find(html)?.groupValues?.get(1)?.toIntOrNull()
                ?: criticsRegex.find(html)?.groupValues?.get(1)?.toIntOrNull()
            if (score != null && score in 0..100) return score
        }
        return null
    }

    private fun fetchLetterboxdRating(
        tmdbId: Int?,
        titleName: String,
        year: Int
    ): Pair<String, String?>? {
        val slug = toMetacriticSlug(titleName)
        val candidates = buildList {
            if (tmdbId != null && tmdbId > 0) add("https://letterboxd.com/tmdb/$tmdbId/")
            if (slug.length >= 2) {
                add("https://letterboxd.com/film/$slug/")
                if (year > 1900) add("https://letterboxd.com/film/$slug-$year/")
            }
        }
        val valRegex = Regex(""""ratingValue"\s*:\s*([0-5](?:\.\d+)?)""")
        val cntRegex = Regex(""""ratingCount"\s*:\s*(\d+)""")
        for (urlStr in candidates) {
            val html = runCatching { httpGetText(urlStr, timeoutMs = 7000) }.getOrNull() ?: continue
            if (html.length < 500) continue
            val rawVal = valRegex.find(html)?.groupValues?.get(1)?.toDoubleOrNull() ?: continue
            if (rawVal in 0.1..5.0) {
                val formatted = String.format(java.util.Locale.US, "%.1f", rawVal)
                val votes = cntRegex.find(html)?.groupValues?.get(1)?.toLongOrNull()
                    ?.takeIf { it > 0L }?.let { formatCompactLong(it) }
                return formatted to votes
            }
        }
        return null
    }

    private fun toMetacriticSlug(raw: String): String = raw.lowercase()
        .replace("&", " and ")
        .replace("'", "")
        .replace("\u2019", "")
        .replace(Regex("""[^a-z0-9]+"""), "-")
        .trim('-')

    private fun fetchMetacriticPage(
        titleName: String,
        year: Int,
        isTv: Boolean
    ): Pair<Int?, List<CriticQuote>>? {
        val baseSlug = toMetacriticSlug(titleName)
        if (baseSlug.length < 2) return null
        val section = if (isTv) "tv" else "movie"
        val candidateUrls = listOf(
            "https://www.metacritic.com/$section/$baseSlug/",
            "https://www.metacritic.com/$section/$baseSlug-$year/"
        )

        for (urlStr in candidateUrls) {
            val html = runCatching { httpGetText(urlStr, timeoutMs = 8000) }.getOrNull() ?: continue
            if (html.length < 500) continue

            var parsedScore: Int? = null
            val parsedQuotes = mutableListOf<CriticQuote>()

            // Parse all JSON-LD script blocks
            val ldRegex = Regex(
                """<script[^>]*type=["']application/ld\+json["'][^>]*>(.*?)</script>""",
                setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
            )
            ldRegex.findAll(html).forEach { match ->
                val rawJson = match.groupValues[1].trim()
                if (rawJson.isBlank()) return@forEach
                runCatching {
                    val objects = mutableListOf<JSONObject>()
                    if (rawJson.startsWith("[")) {
                        val arr = JSONArray(rawJson)
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let { objects.add(it) }
                        }
                    } else if (rawJson.startsWith("{")) {
                        val root = JSONObject(rawJson)
                        objects.add(root)
                        val graph = root.optJSONArray("@graph")
                        if (graph != null) {
                            for (i in 0 until graph.length()) {
                                graph.optJSONObject(i)?.let { objects.add(it) }
                            }
                        }
                    }
                    objects.forEach { obj ->
                        if (parsedScore == null) {
                            val agg = obj.optJSONObject("aggregateRating")
                            val rv = agg?.optString("ratingValue")?.trim()?.toDoubleOrNull()?.toInt()
                            if (rv != null && rv in 1..100) {
                                parsedScore = rv
                            }
                        }
                        val reviews = obj.optJSONArray("review")
                        if (reviews != null) {
                            for (i in 0 until minOf(reviews.length(), 8)) {
                                val r = reviews.optJSONObject(i) ?: continue
                                val body = cleanHtmlText(r.optString("reviewBody")).trim()
                                if (body.length < 24) continue
                                val pub = cleanHtmlText(
                                    r.optJSONObject("publisher")?.optString("name")
                                        ?: r.optString("publisher")
                                ).trim().ifBlank { "Metacritic Critic" }
                                val author = cleanHtmlText(
                                    r.optJSONObject("author")?.optString("name")
                                        ?: r.optString("author")
                                ).trim().ifBlank { null }
                                val rScore = r.optJSONObject("reviewRating")
                                    ?.optString("ratingValue")
                                    ?.trim()
                                    ?.toDoubleOrNull()
                                    ?.toInt()
                                    ?.takeIf { it in 0..100 }
                                parsedQuotes.add(
                                    CriticQuote(
                                        publication = pub,
                                        criticName = author,
                                        score = rScore,
                                        quote = body
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Fallback score extraction from embedded Metacritic state JSON
            if (parsedScore == null) {
                val scoreMatch = Regex(""""criticScoreSummary"\s*:\s*\{[^}]*"score"\s*:\s*(\d{1,3})""").find(html)
                    ?: Regex(""""metascore"\s*:\s*(\d{1,3})""").find(html)
                val fallbackScore = scoreMatch?.groupValues?.get(1)?.toIntOrNull()
                if (fallbackScore != null && fallbackScore in 1..100) {
                    parsedScore = fallbackScore
                }
            }

            // Fallback critic quotes from embedded Metacritic JSON
            if (parsedQuotes.isEmpty()) {
                val quoteRegex = Regex(
                    """"quote"\s*:\s*"([^"]{30,420})"[^}]{0,260}"publicationName"\s*:\s*"([^"]{2,60})""""
                )
                quoteRegex.findAll(html).take(5).forEach { m ->
                    val q = cleanHtmlText(unescapeJsonString(m.groupValues[1])).trim()
                    val pub = cleanHtmlText(unescapeJsonString(m.groupValues[2])).trim()
                    if (q.length >= 28 && pub.isNotBlank()) {
                        parsedQuotes.add(CriticQuote(publication = pub, quote = q))
                    }
                }
            }

            if (parsedScore != null || parsedQuotes.isNotEmpty()) {
                return parsedScore to parsedQuotes
            }
        }
        return null
    }

    private fun fetchTmdbReviews(apiKey: String, tmdbId: Int, isTv: Boolean): List<CriticQuote> {
        return runCatching {
            val mediaType = if (isTv) "tv" else "movie"
            val isBearer = apiKey.length > 40 && apiKey.contains('.')
            val urlStr = if (isBearer) {
                "https://api.themoviedb.org/3/$mediaType/$tmdbId/reviews?language=en-US&page=1"
            } else {
                "https://api.themoviedb.org/3/$mediaType/$tmdbId/reviews?language=en-US&page=1&api_key=${URLEncoder.encode(apiKey, "UTF-8")}"
            }
            val headers = if (isBearer) mapOf("Authorization" to "Bearer $apiKey") else emptyMap()
            val json = httpGetJson(urlStr, headers = headers)
            val results = json.optJSONArray("results") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until minOf(results.length(), 4)) {
                    val item = results.optJSONObject(i) ?: continue
                    val author = item.optString("author").trim().ifBlank { "TMDB Reviewer" }
                    val content = cleanHtmlText(item.optString("content"))
                        .replace(Regex("""\s+"""), " ")
                        .trim()
                    if (content.length < 30) continue
                    val rating10 = item.optJSONObject("author_details")?.optDouble("rating", -1.0) ?: -1.0
                    val score100 = if (rating10 > 0.0) (rating10 * 10.0).toInt().coerceIn(0, 100) else null
                    add(
                        CriticQuote(
                            publication = "TMDB Review",
                            criticName = author,
                            score = score100,
                            quote = content
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun unescapeJsonString(raw: String): String = raw
        .replace("\\\"", "\"")
        .replace("\\n", " ")
        .replace("\\r", " ")
        .replace("\\t", " ")
        .replace("\\/", "/")

    private fun cleanHtmlText(raw: String): String = raw
        .replace(Regex("""<[^>]+>"""), " ")
        .replace("&quot;", "\"")
        .replace("&#34;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
        .replace("&rsquo;", "\u2019")
        .replace("&lsquo;", "\u2018")
        .replace("&rdquo;", "\u201D")
        .replace("&ldquo;", "\u201C")
        .replace("&mdash;", "\u2014")
        .replace("&ndash;", "\u2013")
        .replace("&nbsp;", " ")
        .replace(Regex("""\s+"""), " ")

    private fun httpGetJson(
        urlStr: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 10000
    ): JSONObject {
        val text = httpGetText(urlStr, headers = headers + ("Accept" to "application/json"), timeoutMs = timeoutMs)
        return JSONObject(text)
    }

    private fun httpGetText(
        urlStr: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 10000
    ): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 15; Pixel 8a) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            )
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code for $urlStr")
            }
            return body
        } finally {
            conn.disconnect()
        }
    }
}
