package com.appletv.clone.data

import android.content.Context
import android.os.SystemClock
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class TraktDeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUrl: String,
    val expiresInSec: Int,
    val intervalSec: Int
)

object TraktRepository {
    private const val API_BASE = "https://api.trakt.tv"
    private const val MAX_ITEMS = 50
    private val refreshMutex = Mutex()

    suspend fun requestDeviceCode(clientId: String): Result<TraktDeviceCode> = withContext(Dispatchers.IO) {
        runCatching {
            val cid = clientId.trim()
            if (cid.isBlank()) error("Enter your Trakt Client ID first.")
            val body = JSONObject().put("client_id", cid).toString()
            val (code, raw) = postJson("$API_BASE/oauth/device/code", cid, body)
            if (code !in 200..299) error("Trakt device code HTTP $code")
            val json = JSONObject(raw)
            TraktDeviceCode(
                deviceCode = json.getString("device_code"),
                userCode = json.getString("user_code"),
                verificationUrl = json.optString("verification_url", "https://trakt.tv/activate"),
                expiresInSec = json.optInt("expires_in", 600).coerceIn(60, 1800),
                intervalSec = json.optInt("interval", 5).coerceAtLeast(5)
            )
        }
    }

    /**
     * Spec-compliant Trakt Device Code polling state machine:
     * 200 = approved (save tokens + return success)
     * 400 = pending (wait interval)
     * 429 = slow down (increase interval by +5s)
     * 404/409/410/418 = terminal failure
     */
    suspend fun pollDeviceToken(
        context: Context,
        clientId: String,
        clientSecret: String,
        device: TraktDeviceCode,
        onStatus: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            var intervalSec = device.intervalSec.coerceAtLeast(5).toLong()
            val deadlineMs = SystemClock.elapsedRealtime() + device.expiresInSec * 1000L
            while (SystemClock.elapsedRealtime() < deadlineMs) {
                ensureActive()
                delay(intervalSec * 1000L)
                ensureActive()
                val payload = JSONObject().apply {
                    put("code", device.deviceCode)
                    put("client_id", clientId.trim())
                    put("client_secret", clientSecret.trim())
                }.toString()
                val (httpCode, raw) = postJson("$API_BASE/oauth/device/token", clientId.trim(), payload)
                when (httpCode) {
                    200 -> {
                        val json = JSONObject(raw)
                        val access = json.getString("access_token")
                        val refresh = json.optString("refresh_token", "")
                        val expiresIn = json.optLong("expires_in", 7776000L)
                        val expiryMs = System.currentTimeMillis() + expiresIn * 1000L
                        BackendPreferences.saveTraktTokens(context, access, refresh, expiryMs)
                        return@withContext Result.success(access)
                    }
                    400 -> {
                        val left = ((deadlineMs - SystemClock.elapsedRealtime()) / 1000L).coerceAtLeast(0L)
                        onStatus("Waiting for approval on trakt.tv/activate (${left}s left)...")
                    }
                    429 -> {
                        intervalSec = (intervalSec + 5L).coerceAtMost(30L)
                        onStatus("Rate limited — backing off to ${intervalSec}s...")
                    }
                    404 -> return@withContext Result.failure(IllegalStateException("Invalid device code. Generate a new code."))
                    409 -> return@withContext Result.failure(IllegalStateException("Device code already used. Generate a new code."))
                    410 -> return@withContext Result.failure(IllegalStateException("Device code expired. Generate a new code."))
                    418 -> return@withContext Result.failure(IllegalStateException("Authorization denied on Trakt."))
                    else -> return@withContext Result.failure(IllegalStateException("Trakt auth error HTTP $httpCode"))
                }
            }
            Result.failure(IllegalStateException("Device code timed out. Generate a new code."))
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun resolveValidAccessToken(context: Context): Result<String> = refreshMutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val access = BackendPreferences.loadTraktAccessToken(context)
                val expiry = BackendPreferences.loadTraktTokenExpiryMs(context)
                val now = System.currentTimeMillis()
                if (access.isNotBlank() && (expiry == 0L || expiry > now + 300_000L)) {
                    return@runCatching access
                }
                val refresh = BackendPreferences.loadTraktRefreshToken(context)
                val clientId = BackendPreferences.loadTraktClientId(context)
                val clientSecret = BackendPreferences.loadTraktClientSecret(context)
                if (refresh.isBlank() || clientId.isBlank() || clientSecret.isBlank()) {
                    if (access.isNotBlank()) return@runCatching access
                    error("Trakt not connected. Pair via Device Code or paste Client ID + Access Token.")
                }
                val payload = JSONObject().apply {
                    put("refresh_token", refresh)
                    put("client_id", clientId)
                    put("client_secret", clientSecret)
                    put("redirect_uri", "urn:ietf:wg:oauth:2.0:oob")
                    put("grant_type", "refresh_token")
                }.toString()
                val (code, raw) = postJson("$API_BASE/oauth/token", clientId, payload)
                if (code !in 200..299) error("Trakt token refresh failed (HTTP $code)")
                val json = JSONObject(raw)
                val newAccess = json.getString("access_token")
                val newRefresh = json.optString("refresh_token", refresh)
                val expiresIn = json.optLong("expires_in", 7776000L)
                BackendPreferences.saveTraktTokens(
                    context,
                    newAccess,
                    newRefresh,
                    System.currentTimeMillis() + expiresIn * 1000L
                )
                newAccess
            }
        }
    }

    suspend fun syncWatchlist(
        context: Context,
        tmdbApiKey: String,
        onProgress: (String) -> Unit
    ): Result<List<MediaTitle>> = withContext(Dispatchers.IO) {
        runCatching {
            val clientId = BackendPreferences.loadTraktClientId(context)
            if (clientId.isBlank()) error("Trakt Client ID is required.")
            val token = resolveValidAccessToken(context).getOrThrow()

            onProgress("Fetching Trakt watchlist...")
            val moviesArr = getJsonArray("$API_BASE/sync/watchlist/movies", clientId, token)
            val showsArr = getJsonArray("$API_BASE/sync/watchlist/shows", clientId, token)

            data class TraktSeed(
                val title: String,
                val year: Int,
                val isTv: Boolean,
                val tmdbId: Int?,
                val imdbId: String?
            )

            val seeds = buildList {
                for (i in 0 until moviesArr.length()) {
                    val m = moviesArr.optJSONObject(i)?.optJSONObject("movie") ?: continue
                    val ids = m.optJSONObject("ids")
                    val name = m.optString("title").trim()
                    if (name.isBlank()) continue
                    val tmdb = ids?.optInt("tmdb", -1)?.takeIf { it > 0 }
                    val imdb = ids?.optString("imdb")?.takeIf { it.isNotBlank() && it != "null" }
                    add(TraktSeed(name, m.optInt("year", 2025), false, tmdb, imdb))
                }
                for (i in 0 until showsArr.length()) {
                    val s = showsArr.optJSONObject(i)?.optJSONObject("show") ?: continue
                    val ids = s.optJSONObject("ids")
                    val name = s.optString("title").trim()
                    if (name.isBlank()) continue
                    val tmdb = ids?.optInt("tmdb", -1)?.takeIf { it > 0 }
                    val imdb = ids?.optString("imdb")?.takeIf { it.isNotBlank() && it != "null" }
                    add(TraktSeed(name, s.optInt("year", 2025), true, tmdb, imdb))
                }
            }.take(MAX_ITEMS)

            if (seeds.isEmpty()) return@runCatching emptyList()
            onProgress("Resolving ${seeds.size} Trakt titles...")

            val semaphore = Semaphore(4)
            val resolved = coroutineScope {
                seeds.mapIndexed { idx, seed ->
                    async(Dispatchers.IO) {
                        ensureActive()
                        val pal = paletteFor(seed.title.hashCode() + idx)
                        val base = MediaTitle(
                            id = if (seed.tmdbId != null) {
                                "trakt_${if (seed.isTv) "tv" else "movie"}_${seed.tmdbId}"
                            } else {
                                "trakt_${seed.title.lowercase().hashCode()}_${seed.year}"
                            },
                            title = seed.title,
                            eyebrow = "TRAKT WATCHLIST",
                            category = if (seed.isTv) "TV Show" else "Movie",
                            genre = "Trakt",
                            rating = "Trakt",
                            year = seed.year,
                            runtimeLabel = seed.year.toString(),
                            synopsis = "Synced from your Trakt.tv Watchlist.",
                            heroTint = pal.first,
                            artPrimary = pal.first,
                            artSecondary = pal.second,
                            artHighlight = pal.third,
                            resumeLabel = if (seed.isTv) "Play First Episode" else "Play",
                            badges = listOf("Trakt"),
                            tmdbId = seed.tmdbId,
                            tmdbMediaType = if (seed.isTv) "tv" else "movie",
                            sourceType = "TRAKT",
                            imdbId = seed.imdbId
                        )

                        if (tmdbApiKey.isNotBlank() && seed.tmdbId != null) {
                            semaphore.withPermit {
                                ensureActive()
                                TmdbRepository.fetchTitleDetails(tmdbApiKey, base)
                                    .getOrNull()
                                    ?.copy(
                                        id = base.id,
                                        eyebrow = "TRAKT WATCHLIST",
                                        sourceType = "TRAKT",
                                        imdbId = seed.imdbId ?: base.imdbId
                                    ) ?: base
                            }
                        } else {
                            base
                        }
                    }
                }.awaitAll()
            }

            resolved.distinctBy { it.tmdbId?.let { id -> "${it.tmdbMediaType}:$id" } ?: it.id }
        }
    }

    private val scrobbleScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun scrobbleAsync(
        context: Context,
        action: String,
        title: MediaTitle,
        episode: EpisodeItem?,
        progressPercent: Float
    ) {
        val appCtx = context.applicationContext
        scrobbleScope.launch {
            scrobble(appCtx, action, title, episode, progressPercent)
        }
    }

    suspend fun scrobble(
        context: Context,
        action: String,
        title: MediaTitle,
        episode: EpisodeItem?,
        progressPercent: Float
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clientId = BackendPreferences.loadTraktClientId(context)
            if (clientId.isBlank()) return@runCatching
            val token = resolveValidAccessToken(context).getOrNull() ?: return@runCatching
            val payload = buildScrobblePayload(title, episode, progressPercent) ?: return@runCatching
            val endpoint = when (action.lowercase()) {
                "start" -> "$API_BASE/scrobble/start"
                "pause" -> "$API_BASE/scrobble/pause"
                else -> "$API_BASE/scrobble/stop"
            }
            val (code, _) = postAuthedJson(endpoint, clientId, token, payload.toString())
            if (code !in 200..299 && code != 409) error("Trakt scrobble HTTP $code")
        }
    }

    suspend fun markWatched(
        context: Context,
        title: MediaTitle,
        episode: EpisodeItem? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clientId = BackendPreferences.loadTraktClientId(context)
            if (clientId.isBlank()) return@runCatching
            val token = resolveValidAccessToken(context).getOrNull() ?: return@runCatching
            val ids = JSONObject().apply {
                title.tmdbId?.let { put("tmdb", it) }
                title.imdbId?.takeIf { it.isNotBlank() }?.let { put("imdb", it) }
            }
            if (ids.length() == 0) return@runCatching
            val isTv = title.tmdbMediaType == "tv" || !title.category.equals("Movie", ignoreCase = true)
            val body = JSONObject().apply {
                if (isTv && episode != null) {
                    val epObj = JSONObject().put("number", episode.episodeNumber)
                    val seasonObj = JSONObject()
                        .put("number", episode.seasonNumber)
                        .put("episodes", JSONArray().put(epObj))
                    val showObj = JSONObject()
                        .put("ids", ids)
                        .put("seasons", JSONArray().put(seasonObj))
                    put("shows", JSONArray().put(showObj))
                } else if (isTv) {
                    put("shows", JSONArray().put(JSONObject().put("ids", ids)))
                } else {
                    put("movies", JSONArray().put(JSONObject().put("ids", ids)))
                }
            }
            val (code, _) = postAuthedJson("$API_BASE/sync/history", clientId, token, body.toString())
            if (code !in 200..299) error("Trakt sync/history HTTP $code")
        }
    }

    private fun buildScrobblePayload(title: MediaTitle, episode: EpisodeItem?, progressPercent: Float): JSONObject? {
        val ids = JSONObject().apply {
            title.tmdbId?.let { put("tmdb", it) }
            title.imdbId?.takeIf { it.isNotBlank() }?.let { put("imdb", it) }
        }
        if (ids.length() == 0) return null
        val pct = progressPercent.coerceIn(0f, 100f).toDouble()
        val isTv = title.tmdbMediaType == "tv" || !title.category.equals("Movie", ignoreCase = true)
        return JSONObject().apply {
            put("progress", pct)
            if (isTv) {
                put("show", JSONObject().put("ids", ids))
                put("episode", JSONObject()
                    .put("season", episode?.seasonNumber ?: 1)
                    .put("number", episode?.episodeNumber ?: 1)
                )
            } else {
                put("movie", JSONObject().put("ids", ids))
            }
        }
    }

    private fun postAuthedJson(urlStr: String, clientId: String, accessToken: String, jsonBody: String): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("trakt-api-version", "2")
            setRequestProperty("trakt-api-key", clientId)
            setRequestProperty("Authorization", "Bearer $accessToken")
        }
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(jsonBody) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = if (stream != null) BufferedReader(InputStreamReader(stream)).use { it.readText() } else ""
            code to text
        } finally {
            conn.disconnect()
        }
    }

    private fun postJson(urlStr: String, clientId: String, jsonBody: String): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 12_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("trakt-api-version", "2")
            setRequestProperty("trakt-api-key", clientId)
        }
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(jsonBody) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = if (stream != null) BufferedReader(InputStreamReader(stream)).use { it.readText() } else ""
            code to text
        } finally {
            conn.disconnect()
        }
    }

    private fun getJsonArray(urlStr: String, clientId: String, accessToken: String): JSONArray {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("trakt-api-version", "2")
            setRequestProperty("trakt-api-key", clientId)
            setRequestProperty("Authorization", "Bearer $accessToken")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = if (stream != null) BufferedReader(InputStreamReader(stream)).use { it.readText() } else ""
            if (code !in 200..299) error("Trakt API HTTP $code")
            JSONArray(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun paletteFor(seed: Int): Triple<Color, Color, Color> {
        val palettes = listOf(
            Triple(Color(0xFF2B1218), Color(0xFF12070A), Color(0xFFED1C24)),
            Triple(Color(0xFF1B192C), Color(0xFF0C0B16), Color(0xFF9F42C6)),
            Triple(Color(0xFF13222E), Color(0xFF081018), Color(0xFF4BA3FF))
        )
        return palettes[(seed and 0x7FFFFFFF) % palettes.size]
    }
}
