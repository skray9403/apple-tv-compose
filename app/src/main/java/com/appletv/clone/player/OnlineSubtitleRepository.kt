package com.appletv.clone.player

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.media3.common.MimeTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

@Immutable
data class OnlineSubtitleResult(
    val id: String,
    val languageCode: String,
    val languageName: String,
    val source: String,
    val format: String,
    val url: String,
    val isHearingImpaired: Boolean = false
)

data class DownloadedSubtitle(
    val uri: Uri,
    val rawText: String,
    val mimeType: String,
    val extension: String,
    val label: String,
    val languageCode: String
)

data class SubtitleAppearancePrefs(
    val textScale: Float = 1.0f,
    val hdrDimMode: String = "AUTO", // "AUTO", "DIM", "BRIGHT"
    val translucentBox: Boolean = false
)

object OnlineSubtitleRepository {
    private const val PREFS_NAME = "appletv_subtitle_prefs"
    private const val USER_AGENT = "AppleTVCompose/3.2.0 (Android)"

    fun loadAppearancePrefs(context: Context): SubtitleAppearancePrefs {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return SubtitleAppearancePrefs(
            textScale = sp.getFloat("text_scale", 1.0f).coerceIn(0.75f, 1.75f),
            hdrDimMode = sp.getString("hdr_dim_mode", "AUTO") ?: "AUTO",
            translucentBox = sp.getBoolean("translucent_box", false)
        )
    }

    fun saveAppearancePrefs(context: Context, prefs: SubtitleAppearancePrefs) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat("text_scale", prefs.textScale)
            .putString("hdr_dim_mode", prefs.hdrDimMode)
            .putBoolean("translucent_box", prefs.translucentBox)
            .apply()
    }

    suspend fun searchSubtitles(
        imdbId: String?,
        season: Int? = null,
        episode: Int? = null
    ): List<OnlineSubtitleResult> = withContext(Dispatchers.IO) {
        val cleanImdb = imdbId?.trim()?.takeIf { it.startsWith("tt") } ?: return@withContext emptyList()
        val results = mutableListOf<OnlineSubtitleResult>()

        // 1. Wyzie Subs (zero-key aggregator across OpenSubtitles, SubDL, Subf2m)
        runCatching {
            val query = buildString {
                append("https://sub.wyzie.ru/search?id=").append(cleanImdb)
                if (season != null && episode != null && season > 0 && episode > 0) {
                    append("&season=").append(season).append("&episode=").append(episode)
                }
            }
            val body = httpGet(query)
            if (body.startsWith("[")) {
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url").trim()
                    if (url.isBlank()) continue
                    val langCode = obj.optString("language", "en").lowercase()
                    val display = obj.optString("display").ifBlank { languageDisplayName(langCode) }
                    val fmt = obj.optString("format", "srt").lowercase()
                    val src = obj.optString("source", "Wyzie").replaceFirstChar { it.uppercase() }
                    val hi = obj.optBoolean("isHearingImpaired", false)
                    val id = obj.optString("id").ifBlank { "wyzie_${url.hashCode()}" }
                    results.add(
                        OnlineSubtitleResult(
                            id = id,
                            languageCode = langCode,
                            languageName = display,
                            source = src,
                            format = fmt,
                            url = url,
                            isHearingImpaired = hi
                        )
                    )
                }
            }
        }

        // 2. OpenSubtitles v3 Stremio Addon (zero-key fallback / supplement)
        if (results.size < 8) {
            runCatching {
                val isSeries = season != null && episode != null && season > 0 && episode > 0
                val type = if (isSeries) "series" else "movie"
                val idPart = if (isSeries) "$cleanImdb:$season:$episode" else cleanImdb
                val url = "https://opensubtitles-v3.strem.io/subtitles/$type/$idPart.json"
                val body = httpGet(url)
                if (body.startsWith("{")) {
                    val arr = JSONObject(body).optJSONArray("subtitles") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val subUrl = obj.optString("url").trim()
                        if (subUrl.isBlank()) continue
                        val langCode = obj.optString("lang", "eng").lowercase()
                        val id = obj.optString("id").ifBlank { "os3_${subUrl.hashCode()}" }
                        val ext = if (subUrl.contains(".vtt", ignoreCase = true)) "vtt" else "srt"
                        results.add(
                            OnlineSubtitleResult(
                                id = id,
                                languageCode = langCode,
                                languageName = languageDisplayName(langCode),
                                source = "OpenSubtitles",
                                format = ext,
                                url = subUrl,
                                isHearingImpaired = false
                            )
                        )
                    }
                }
            }
        }

        results
            .distinctBy { it.url }
            .sortedWith(
                compareByDescending<OnlineSubtitleResult> {
                    it.languageCode == "en" || it.languageCode == "eng"
                }.thenBy { it.languageName }
                    .thenBy { it.isHearingImpaired }
            )
            .take(40)
    }

    suspend fun downloadSubtitleToCache(
        context: Context,
        item: OnlineSubtitleResult
    ): Result<DownloadedSubtitle> = withContext(Dispatchers.IO) {
        runCatching {
            val rawText = httpGet(item.url).removePrefix("\uFEFF")
            if (rawText.isBlank()) error("Empty subtitle response")
            val isVtt = item.format.equals("vtt", ignoreCase = true) || rawText.trimStart().startsWith("WEBVTT")
            val ext = if (isVtt) "vtt" else "srt"
            val mime = if (isVtt) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
            val dir = File(context.cacheDir, "subtitles").apply { mkdirs() }
            val outFile = File(dir, "sub_${item.id.hashCode().toUInt()}.$ext")
            outFile.writeText(rawText, Charsets.UTF_8)
            val label = buildString {
                append(item.languageName)
                if (item.isHearingImpaired) append(" (CC)")
                append(" · ").append(item.source)
            }
            DownloadedSubtitle(
                uri = Uri.fromFile(outFile),
                rawText = rawText,
                mimeType = mime,
                extension = ext,
                label = label,
                languageCode = item.languageCode.take(2).ifBlank { "en" }
            )
        }
    }

    fun writeShiftedSubtitle(
        context: Context,
        downloaded: DownloadedSubtitle,
        offsetMs: Long
    ): Uri {
        val dir = File(context.cacheDir, "subtitles").apply { mkdirs() }
        val shiftedText = if (offsetMs == 0L) downloaded.rawText else shiftSrtOrVtt(downloaded.rawText, offsetMs)
        val outFile = File(dir, "shifted_${downloaded.label.hashCode().toUInt()}_${offsetMs}.${downloaded.extension}")
        outFile.writeText(shiftedText, Charsets.UTF_8)
        return Uri.fromFile(outFile)
    }

    private val CUE_LINE_REGEX = Regex(
        """(\d{1,2}:)?(\d{2}):(\d{2})([,.])(\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})([,.])(\d{3})"""
    )

    fun shiftSrtOrVtt(raw: String, offsetMs: Long): String {
        if (offsetMs == 0L) return raw
        return CUE_LINE_REGEX.replace(raw) { m ->
            val h1 = m.groupValues[1].removeSuffix(":").toLongOrNull() ?: 0L
            val m1 = m.groupValues[2].toLong()
            val s1 = m.groupValues[3].toLong()
            val sep1 = m.groupValues[4]
            val ms1 = m.groupValues[5].toLong()

            val h2 = m.groupValues[6].removeSuffix(":").toLongOrNull() ?: 0L
            val m2 = m.groupValues[7].toLong()
            val s2 = m.groupValues[8].toLong()
            val sep2 = m.groupValues[9]
            val ms2 = m.groupValues[10].toLong()

            val start = ((h1 * 3600L + m1 * 60L + s1) * 1000L + ms1 + offsetMs).coerceAtLeast(0L)
            val end = ((h2 * 3600L + m2 * 60L + s2) * 1000L + ms2 + offsetMs).coerceAtLeast(start + 100L)

            "${formatCueTime(start, sep1)} --> ${formatCueTime(end, sep2)}"
        }
    }

    private fun formatCueTime(totalMs: Long, sep: String): String {
        val h = totalMs / 3_600_000L
        val m = (totalMs % 3_600_000L) / 60_000L
        val s = (totalMs % 60_000L) / 1000L
        val ms = totalMs % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d%s%03d", h, m, s, sep, ms)
    }

    private fun languageDisplayName(code: String): String {
        val c = code.lowercase().trim()
        val mapped = when (c) {
            "eng", "en" -> "English"
            "hin", "hi" -> "Hindi"
            "spa", "es" -> "Spanish"
            "fre", "fra", "fr" -> "French"
            "ger", "deu", "de" -> "German"
            "ita", "it" -> "Italian"
            "por", "pt" -> "Portuguese"
            "jpn", "ja" -> "Japanese"
            "kor", "ko" -> "Korean"
            "ara", "ar" -> "Arabic"
            "rus", "ru" -> "Russian"
            "zho", "chi", "zh" -> "Chinese"
            "tam", "ta" -> "Tamil"
            "tel", "te" -> "Telugu"
            else -> Locale(c).displayLanguage.takeIf { it.isNotBlank() && !it.equals(c, ignoreCase = true) } ?: c.uppercase()
        }
        return mapped
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json, text/plain, */*")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else return ""
            stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
