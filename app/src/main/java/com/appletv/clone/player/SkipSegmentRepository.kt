package com.appletv.clone.player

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
data class SkipSegment(
    val label: String,
    val startMs: Long,
    val endMs: Long
)

/**
 * Fetches Intro / Recap / Credits skip timestamps (Milestone 3 / v25).
 * Sources:
 *  1. IntroDB (api.introdb.app / api.theintrodb.org) keyed by IMDb ID + Season + Episode
 *  2. Embedded MKV / MP4 Chapter metadata passed in from Media3 ExoPlayer
 */
object SkipSegmentRepository {
    private const val TAG = "SkipSegmentRepo"
    private val cache = ConcurrentHashMap<String, List<SkipSegment>>()

    private val introChapterKeywords = listOf(
        "intro", "opening", "title sequence", "main title", "theme song", "op"
    )
    private val recapChapterKeywords = listOf(
        "recap", "previously", "last time"
    )

    fun parseChapterSkipSegment(
        chapterTitle: String,
        startMs: Long,
        endMs: Long
    ): SkipSegment? {
        if (endMs <= startMs || endMs - startMs < 5_000L || endMs - startMs > 240_000L) return null
        val norm = chapterTitle.trim().lowercase()
        if (norm.isBlank()) return null
        return when {
            introChapterKeywords.any { kw -> norm == kw || norm.contains(kw) } ->
                SkipSegment(label = "Skip Intro", startMs = startMs, endMs = endMs)
            recapChapterKeywords.any { kw -> norm == kw || norm.contains(kw) } ->
                SkipSegment(label = "Skip Recap", startMs = startMs, endMs = endMs)
            else -> null
        }
    }

    suspend fun fetchSkipSegments(
        imdbId: String?,
        season: Int?,
        episode: Int?
    ): List<SkipSegment> = withContext(Dispatchers.IO) {
        val cleanImdb = imdbId?.trim()?.takeIf { it.startsWith("tt") } ?: return@withContext emptyList()
        val s = season?.takeIf { it > 0 } ?: return@withContext emptyList()
        val e = episode?.takeIf { it > 0 } ?: return@withContext emptyList()
        val key = "${cleanImdb}_s${s}_e${e}"
        cache[key]?.let { return@withContext it }

        val segments = mutableListOf<SkipSegment>()

        // 1. IntroDB (api.introdb.app)
        runCatching {
            val encodedId = URLEncoder.encode(cleanImdb, "UTF-8")
            val body = httpGet("https://api.introdb.app/intro?imdb_id=$encodedId&season=$s&episode=$e")
            if (body.startsWith("{")) {
                val obj = JSONObject(body)
                val startSec = obj.optDouble("start_sec", obj.optDouble("start", -1.0))
                val endSec = obj.optDouble("end_sec", obj.optDouble("end", -1.0))
                if (startSec >= 0.0 && endSec > startSec + 5.0) {
                    segments.add(
                        SkipSegment(
                            label = "Skip Intro",
                            startMs = (startSec * 1000.0).toLong(),
                            endMs = (endSec * 1000.0).toLong()
                        )
                    )
                }
            }
        }.onFailure { Log.d(TAG, "introdb.app miss for $key: ${it.message}") }

        // 2. TheIntroDB fallback (api.theintrodb.org)
        if (segments.isEmpty()) {
            runCatching {
                val encodedId = URLEncoder.encode(cleanImdb, "UTF-8")
                val body = httpGet("https://api.theintrodb.org/v1/media?imdb_id=$encodedId&season=$s&episode=$e")
                if (body.startsWith("{")) {
                    val root = JSONObject(body)
                    parseTimestampArray(root.optJSONArray("intro"), "Skip Intro", segments)
                    parseTimestampArray(root.optJSONArray("recap"), "Skip Recap", segments)
                }
            }.onFailure { Log.d(TAG, "theintrodb.org miss for $key: ${it.message}") }
        }

        val finalList = segments.distinctBy { "${it.label}_${it.startMs / 1000}" }
        cache[key] = finalList
        finalList
    }

    private fun parseTimestampArray(arr: JSONArray?, label: String, out: MutableList<SkipSegment>) {
        if (arr == null || arr.length() == 0) return
        val first = arr.optJSONObject(0) ?: return
        val startMs = when {
            first.has("start_ms") -> first.optLong("start_ms", -1L)
            first.has("start_sec") -> (first.optDouble("start_sec", -1.0) * 1000.0).toLong()
            else -> -1L
        }
        val endMs = when {
            first.has("end_ms") -> first.optLong("end_ms", -1L)
            first.has("end_sec") -> (first.optDouble("end_sec", -1.0) * 1000.0).toLong()
            else -> -1L
        }
        if (startMs >= 0L && endMs > startMs + 5_000L) {
            out.add(SkipSegment(label = label, startMs = startMs, endMs = endMs))
        }
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 6000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "AppleTVCompose/3.2")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty().trim()
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return body
        } finally {
            conn.disconnect()
        }
    }
}
