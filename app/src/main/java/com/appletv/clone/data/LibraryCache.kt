package com.appletv.clone.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Atomic JSON cache for scanned local, Google Drive, Letterboxd, and Trakt libraries.
 * Writes to .tmp and renames so interrupted writes never corrupt the library.
 * Never persists volatile streamHeaders.
 */
object LibraryCache {
    private const val CACHE_FILE = "library_cache.json"

    suspend fun save(context: Context, titles: List<MediaTitle>, cacheName: String = CACHE_FILE) = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray()
            titles.forEach { t ->
                val obj = JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("eyebrow", t.eyebrow ?: "")
                    put("category", t.category)
                    put("genre", t.genre)
                    put("rating", t.rating)
                    put("year", t.year)
                    put("runtimeLabel", t.runtimeLabel)
                    put("synopsis", t.synopsis)
                    put("artPrimary", t.artPrimary.toArgb())
                    put("artSecondary", t.artSecondary.toArgb())
                    put("artHighlight", t.artHighlight.toArgb())
                    put("seasonsCount", t.seasonsCount)
                    put("resumeLabel", t.resumeLabel)
                    put("tmdbId", t.tmdbId ?: -1)
                    put("tmdbMediaType", t.tmdbMediaType ?: "")
                    put("posterUrl", t.posterUrl ?: "")
                    put("backdropUrl", t.backdropUrl ?: "")
                    put("logoUrl", t.logoUrl ?: "")
                    put("localUri", t.localUri ?: "")
                    put("fileName", t.fileName ?: "")
                    put("sourceType", t.sourceType)
                    put("imdbId", t.imdbId ?: "")
                    put("letterboxdRating", t.letterboxdRating ?: "")
                    put("letterboxdWatchedDate", t.letterboxdWatchedDate ?: "")
                    put("badges", JSONArray(t.badges))
                    val eps = JSONArray()
                    t.episodes.forEach { e ->
                        eps.put(JSONObject().apply {
                            put("id", e.id)
                            put("seasonNumber", e.seasonNumber)
                            put("episodeNumber", e.episodeNumber)
                            put("title", e.title)
                            put("synopsis", e.synopsis)
                            put("durationMin", e.durationMin)
                            put("releaseDate", e.releaseDate)
                            put("accentTop", e.accentTop.toArgb())
                            put("accentBottom", e.accentBottom.toArgb())
                            put("stillUrl", e.stillUrl ?: "")
                            put("localUri", e.localUri ?: "")
                        })
                    }
                    put("episodes", eps)
                }
                arr.put(obj)
            }
            val tmp = File(context.filesDir, "$cacheName.tmp")
            val dst = File(context.filesDir, cacheName)
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            tmp.renameTo(dst)
        }
    }

    suspend fun load(context: Context, cacheName: String = CACHE_FILE): List<MediaTitle> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(context.filesDir, cacheName)
            if (!file.exists()) return@runCatching emptyList()
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val p = Color(o.optInt("artPrimary", 0xFF1A2838.toInt()))
                    val s = Color(o.optInt("artSecondary", 0xFF0A111A.toInt()))
                    val h = Color(o.optInt("artHighlight", 0xFF3E6B94.toInt()))
                    val badgesArr = o.optJSONArray("badges")
                    val badges = buildList {
                        if (badgesArr != null) {
                            for (b in 0 until badgesArr.length()) add(badgesArr.optString(b))
                        }
                    }
                    val epsArr = o.optJSONArray("episodes")
                    val episodes = buildList {
                        if (epsArr != null) {
                            for (k in 0 until epsArr.length()) {
                                val e = epsArr.optJSONObject(k) ?: continue
                                add(
                                    EpisodeItem(
                                        id = e.optString("id"),
                                        seasonNumber = e.optInt("seasonNumber", 1),
                                        episodeNumber = e.optInt("episodeNumber", 1),
                                        title = e.optString("title"),
                                        synopsis = e.optString("synopsis"),
                                        durationMin = e.optInt("durationMin", 42),
                                        releaseDate = e.optString("releaseDate"),
                                        accentTop = Color(e.optInt("accentTop", p.toArgb())),
                                        accentBottom = Color(e.optInt("accentBottom", s.toArgb())),
                                        stillUrl = e.optString("stillUrl").takeIf { it.isNotBlank() },
                                        localUri = e.optString("localUri").takeIf { it.isNotBlank() }
                                    )
                                )
                            }
                        }
                    }
                    val tmdbIdRaw = o.optInt("tmdbId", -1)
                    add(
                        MediaTitle(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            eyebrow = o.optString("eyebrow").takeIf { it.isNotBlank() },
                            category = o.optString("category", "Movie"),
                            genre = o.optString("genre", "Local Video"),
                            rating = o.optString("rating", "Local"),
                            year = o.optInt("year", 2025),
                            runtimeLabel = o.optString("runtimeLabel"),
                            synopsis = o.optString("synopsis"),
                            heroTint = p,
                            artPrimary = p,
                            artSecondary = s,
                            artHighlight = h,
                            seasonsCount = o.optInt("seasonsCount", 1),
                            resumeLabel = o.optString("resumeLabel", "Play"),
                            badges = badges,
                            episodes = episodes,
                            tmdbId = tmdbIdRaw.takeIf { it > 0 },
                            tmdbMediaType = o.optString("tmdbMediaType").takeIf { it.isNotBlank() },
                            posterUrl = o.optString("posterUrl").takeIf { it.isNotBlank() },
                            backdropUrl = o.optString("backdropUrl").takeIf { it.isNotBlank() },
                            letterboxdRating = o.optString("letterboxdRating").takeIf { it.isNotBlank() },
                            letterboxdWatchedDate = o.optString("letterboxdWatchedDate").takeIf { it.isNotBlank() },
                            logoUrl = o.optString("logoUrl").takeIf { it.isNotBlank() },
                            localUri = o.optString("localUri").takeIf { it.isNotBlank() },
                            fileName = o.optString("fileName").takeIf { it.isNotBlank() },
                            sourceType = o.optString("sourceType", "LOCAL"),
                            imdbId = o.optString("imdbId").takeIf { it.isNotBlank() },
                            streamHeaders = emptyMap()
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
