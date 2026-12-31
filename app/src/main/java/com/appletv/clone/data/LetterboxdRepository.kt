package com.appletv.clone.data

import android.util.Xml
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs

object LetterboxdRepository {
    private val imgRegex = Regex("""<img[^>]+src="([^"]+)"""")
    private val htmlTagRegex = Regex("<[^>]+>")

    private val palettes = listOf(
        Triple(Color(0xFF1C2923), Color(0xFF0A120E), Color(0xFF00E054)),
        Triple(Color(0xFF2B2118), Color(0xFF120C08), Color(0xFFFF8000)),
        Triple(Color(0xFF182530), Color(0xFF091017), Color(0xFF40BCF4)),
        Triple(Color(0xFF251E2E), Color(0xFF0F0B14), Color(0xFF7B5FA6))
    )

    private fun paletteFor(seed: Int): Triple<Color, Color, Color> =
        palettes[abs(seed) % palettes.size]

    private fun formatStars(ratingStr: String): String? {
        val rating = ratingStr.toFloatOrNull() ?: return null
        val full = rating.toInt().coerceIn(0, 5)
        val hasHalf = (rating - full) >= 0.4f
        val sb = StringBuilder()
        repeat(full) { sb.append("★") }
        if (hasHalf) sb.append("½")
        return sb.toString().ifBlank { null }
    }

    suspend fun fetchPublicDiary(username: String): Result<List<MediaTitle>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUser = username.trim()
                .removePrefix("https://letterboxd.com/")
                .removePrefix("http://letterboxd.com/")
                .removePrefix("letterboxd.com/")
                .trim('/')
                .removePrefix("@")
            require(cleanUser.isNotBlank()) { "Letterboxd username is empty" }

            val url = URL("https://letterboxd.com/$cleanUser/rss/")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 12000
                setRequestProperty("User-Agent", "AppleTVCompose/3.2 (Android)")
                setRequestProperty("Accept", "application/rss+xml, application/xml, text/xml")
            }
            val xml = try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("Letterboxd HTTP $code for @$cleanUser")
                }
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }

            parseRss(xml, cleanUser)
        }
    }

    private fun parseRss(xml: String, username: String): List<MediaTitle> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(StringReader(xml))
        }
        val items = mutableListOf<MediaTitle>()
        var inItem = false
        var currentTag = ""

        var itemTitle = ""
        var filmTitle = ""
        var filmYear = ""
        var memberRating = ""
        var watchedDate = ""
        var tmdbMovieId = ""
        var description = ""
        var link = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.orEmpty()
                    currentTag = tag
                    if (tag == "item") {
                        inItem = true
                        itemTitle = ""
                        filmTitle = ""
                        filmYear = ""
                        memberRating = ""
                        watchedDate = ""
                        tmdbMovieId = ""
                        description = ""
                        link = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inItem) {
                        val text = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> itemTitle += text
                            "letterboxd:filmTitle" -> filmTitle += text
                            "letterboxd:filmYear" -> filmYear += text
                            "letterboxd:memberRating" -> memberRating += text
                            "letterboxd:watchedDate" -> watchedDate += text
                            "tmdb:movieId" -> tmdbMovieId += text
                            "description" -> description += text
                            "link" -> link += text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item" && inItem) {
                        inItem = false
                        val resolvedTitle = filmTitle.trim().ifBlank {
                            itemTitle.trim().substringBefore(",").substringBefore(" - ")
                        }
                        if (resolvedTitle.isNotBlank()) {
                            val posterUrl = imgRegex.find(description)?.groupValues?.getOrNull(1)
                            val cleanReview = description
                                .replace(htmlTagRegex, " ")
                                .replace("&amp;", "&")
                                .replace("&quot;", "\"")
                                .replace("&#39;", "'")
                                .replace(Regex("\\s+"), " ")
                                .trim()
                            val stars = formatStars(memberRating.trim())
                            val yearInt = filmYear.trim().toIntOrNull() ?: 2025
                            val tmdbInt = tmdbMovieId.trim().toIntOrNull()
                            val seed = tmdbInt ?: resolvedTitle.hashCode()
                            val pal = paletteFor(seed)
                            val watchedLabel = watchedDate.trim().takeIf { it.isNotBlank() }?.let { "Watched $it" }

                            items.add(
                                MediaTitle(
                                    id = "lb_${tmdbInt ?: abs(link.hashCode())}_${items.size}",
                                    title = resolvedTitle,
                                    eyebrow = stars?.let { "LETTERBOXD $it" } ?: "LETTERBOXD @$username",
                                    category = "Movie",
                                    genre = watchedLabel ?: "Letterboxd Diary",
                                    rating = stars ?: "Logged",
                                    year = yearInt,
                                    runtimeLabel = watchedLabel ?: "Letterboxd",
                                    synopsis = cleanReview.ifBlank { "Logged on Letterboxd by @$username." },
                                    heroTint = pal.first,
                                    artPrimary = pal.first,
                                    artSecondary = pal.second,
                                    artHighlight = pal.third,
                                    resumeLabel = "Play Movie",
                                    tmdbId = tmdbInt,
                                    tmdbMediaType = if (tmdbInt != null) "movie" else null,
                                    posterUrl = posterUrl,
                                    backdropUrl = posterUrl,
                                    letterboxdRating = stars,
                                    letterboxdWatchedDate = watchedLabel
                                )
                            )
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return items.take(20)
    }
}
