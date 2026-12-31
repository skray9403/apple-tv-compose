package com.appletv.clone.data

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

@Immutable
data class PersonProfile(
    val name: String,
    val role: String,
    val profileUrl: String? = null,
    val biography: String? = null,
    val birthday: String? = null,
    val placeOfBirth: String? = null,
    val knownForDepartment: String? = null,
    val credits: List<MediaTitle> = emptyList()
)

/**
 * Fetches actor/director biography, headshot, and filmography (Milestone 2 / v24).
 * Uses TMDB `/person/{id}?append_to_response=combined_credits` when a TMDB key is available,
 * and gracefully falls back to matching the user's own library + Cinemeta when zero-key/offline.
 */
object PersonRepository {
    private const val TAG = "PersonRepo"
    private const val TMDB_BASE = "https://api.themoviedb.org/3"
    private const val IMG_POSTER = "https://image.tmdb.org/t/p/w500"
    private const val IMG_BACKDROP = "https://image.tmdb.org/t/p/w780"
    private const val IMG_PROFILE = "https://image.tmdb.org/t/p/w300"

    private val cache = ConcurrentHashMap<String, PersonProfile>()

    private val palettes = listOf(
        Triple(Color(0xFF1A2838), Color(0xFF0A111A), Color(0xFF3E6B94)),
        Triple(Color(0xFF2B1D2E), Color(0xFF120A14), Color(0xFF7B4A82)),
        Triple(Color(0xFF2C2218), Color(0xFF120D09), Color(0xFF8C6239)),
        Triple(Color(0xFF172B24), Color(0xFF091410), Color(0xFF3B7A62)),
        Triple(Color(0xFF2E1A1E), Color(0xFF14090B), Color(0xFF8C3B4A))
    )

    private fun paletteFor(seed: Int) = palettes[abs(seed) % palettes.size]

    suspend fun fetchPersonProfile(
        person: CastMember,
        tmdbApiKey: String
    ): PersonProfile = withContext(Dispatchers.IO) {
        val cacheKey = "${person.id}_${person.name.lowercase().trim()}_${tmdbApiKey.isNotBlank()}"
        cache[cacheKey]?.let { return@withContext it }

        val key = tmdbApiKey.trim()
        if (key.isNotBlank()) {
            val tmdbResult = runCatching { fetchFromTmdb(person, key) }
                .onFailure { Log.w(TAG, "TMDB person fetch failed for ${person.name}: ${it.message}") }
                .getOrNull()
            if (tmdbResult != null) {
                cache[cacheKey] = tmdbResult
                return@withContext tmdbResult
            }
        }

        // Zero-key fallback: return basic profile (UI still merges user's local/Drive library appearances)
        val fallback = PersonProfile(
            name = person.name,
            role = person.role,
            profileUrl = person.profileUrl,
            knownForDepartment = person.role
        )
        cache[cacheKey] = fallback
        fallback
    }

    fun matchInUserLibrary(credit: MediaTitle, userLibrary: List<MediaTitle>): MediaTitle? {
        if (userLibrary.isEmpty()) return null
        val cImdb = credit.imdbId?.takeIf { it.startsWith("tt") }
        if (cImdb != null) {
            userLibrary.firstOrNull { it.imdbId.equals(cImdb, ignoreCase = true) }?.let { return it }
        }
        if (credit.tmdbId != null) {
            userLibrary.firstOrNull { it.tmdbId == credit.tmdbId }?.let { return it }
        }
        val normCredit = normalizeTitle(credit.title)
        return userLibrary.firstOrNull { lib ->
            normalizeTitle(lib.title) == normCredit &&
                (credit.year <= 1900 || lib.year <= 1900 || abs(lib.year - credit.year) <= 1)
        }
    }

    fun findLibraryAppearances(personName: String, userLibrary: List<MediaTitle>): List<MediaTitle> {
        val norm = personName.trim().lowercase()
        if (norm.length < 2) return emptyList()
        return userLibrary.filter { title ->
            title.castAndCrew.any { it.name.trim().lowercase() == norm }
        }.distinctBy { it.id }
    }

    private fun normalizeTitle(raw: String): String = raw.lowercase()
        .replace(Regex("""[^a-z0-9]"""), "")

    private fun fetchFromTmdb(person: CastMember, apiKey: String): PersonProfile? {
        val directId = person.id.removePrefix("tmdb_person_").toIntOrNull()
        val personId = directId ?: run {
            val encoded = URLEncoder.encode(person.name.trim(), "UTF-8")
            val searchJson = tmdbGetJson("/search/person?query=$encoded&include_adult=false&page=1", apiKey)
            val results = searchJson.optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            results.optJSONObject(0)?.optInt("id", -1)?.takeIf { it > 0 } ?: return null
        }

        val json = tmdbGetJson("/person/$personId?append_to_response=combined_credits&language=en-US", apiKey)
        val name = json.optString("name").ifBlank { person.name }
        val bio = json.optString("biography").trim().takeIf { it.isNotBlank() }
        val birthday = json.optString("birthday").trim().takeIf { it.isNotBlank() && it != "null" }
        val birthPlace = json.optString("place_of_birth").trim().takeIf { it.isNotBlank() && it != "null" }
        val dept = json.optString("known_for_department").trim().takeIf { it.isNotBlank() } ?: person.role
        val profilePath = json.optString("profile_path").takeIf { it.isNotBlank() && it != "null" }
        val profileUrl = profilePath?.let { "$IMG_PROFILE$it" } ?: person.profileUrl

        val combined = json.optJSONObject("combined_credits")
        val rawItems = mutableListOf<Pair<Double, MediaTitle>>()
        listOf("cast", "crew").forEach { bucket ->
            val arr = combined?.optJSONArray(bucket) ?: return@forEach
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val mediaType = obj.optString("media_type").ifBlank { "movie" }
                if (mediaType != "movie" && mediaType != "tv") continue
                val id = obj.optInt("id", 0)
                if (id <= 0) continue
                val titleStr = if (mediaType == "tv") {
                    obj.optString("name").ifBlank { obj.optString("original_name") }
                } else {
                    obj.optString("title").ifBlank { obj.optString("original_title") }
                }.trim()
                if (titleStr.isBlank()) continue
                val posterPath = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" } ?: continue
                val backdropPath = obj.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
                val dateStr = if (mediaType == "tv") obj.optString("first_air_date") else obj.optString("release_date")
                val year = dateStr.take(4).toIntOrNull() ?: 0
                val voteAvg = obj.optDouble("vote_average", 0.0)
                val pop = obj.optDouble("popularity", 0.0)
                val pal = paletteFor(id)
                val roleNote = obj.optString("character").ifBlank { obj.optString("job") }.trim()

                val mediaTitle = MediaTitle(
                    id = "tmdb_${mediaType}_$id",
                    title = titleStr,
                    eyebrow = roleNote.takeIf { it.isNotBlank() },
                    category = if (mediaType == "tv") "TV Show" else "Movie",
                    genre = if (mediaType == "tv") "Series" else "Movie",
                    rating = if (voteAvg > 0.0) String.format(java.util.Locale.US, "TMDB %.1f", voteAvg) else "",
                    year = year,
                    runtimeLabel = if (year > 1900) year.toString() else "",
                    synopsis = obj.optString("overview").trim(),
                    heroTint = pal.first,
                    artPrimary = pal.first,
                    artSecondary = pal.second,
                    artHighlight = pal.third,
                    tmdbId = id,
                    tmdbMediaType = mediaType,
                    posterUrl = "$IMG_POSTER$posterPath",
                    backdropUrl = backdropPath?.let { "$IMG_BACKDROP$it" },
                    sourceType = "TMDB"
                )
                rawItems.add(pop to mediaTitle)
            }
        }

        val sortedCredits = rawItems
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { "${it.tmdbMediaType}_${it.tmdbId}" }
            .take(24)

        return PersonProfile(
            name = name,
            role = person.role,
            profileUrl = profileUrl,
            biography = bio,
            birthday = birthday,
            placeOfBirth = birthPlace,
            knownForDepartment = dept,
            credits = sortedCredits
        )
    }

    private fun tmdbGetJson(path: String, apiKey: String): JSONObject {
        val isBearer = apiKey.length > 40 && apiKey.contains('.')
        val sep = if (path.contains("?")) "&" else "?"
        val urlStr = if (isBearer) "$TMDB_BASE$path" else "$TMDB_BASE$path${sep}api_key=${URLEncoder.encode(apiKey, "UTF-8")}"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 12000
            setRequestProperty("Accept", "application/json")
            if (isBearer) setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("TMDB HTTP $code")
            return JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }
}
