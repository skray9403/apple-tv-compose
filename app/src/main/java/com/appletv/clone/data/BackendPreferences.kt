package com.appletv.clone.data

import android.content.Context
import org.json.JSONObject

data class TitleTrackMemory(
    val audioLang: String? = null,
    val subLang: String? = null,
    val subDisabled: Boolean = false,
    val subOffsetMs: Long = 0L,
    val speed: Float = 1.0f
)

object BackendPreferences {
    private const val PREFS_NAME = "apple_tv_backend_prefs"
    private const val KEY_TMDB_API_KEY = "tmdb_api_key"
    private const val KEY_LETTERBOXD_USERNAME = "letterboxd_username"
    private const val KEY_DRIVE_ACCESS_TOKEN = "drive_access_token"
    private const val KEY_DRIVE_TOKEN_EXPIRY = "drive_token_expiry_ms"
    private const val KEY_DRIVE_CLIENT_ID = "drive_client_id"
    private const val KEY_DRIVE_CLIENT_SECRET = "drive_client_secret"
    private const val KEY_DRIVE_REFRESH_TOKEN = "drive_refresh_token"
    private const val KEY_DRIVE_FOLDER_ID = "drive_folder_id"

    // Phase 3: Trakt.tv + Stremio Addons
    private const val KEY_TRAKT_CLIENT_ID = "trakt_client_id"
    private const val KEY_TRAKT_CLIENT_SECRET = "trakt_client_secret"
    private const val KEY_TRAKT_ACCESS_TOKEN = "trakt_access_token"
    private const val KEY_TRAKT_REFRESH_TOKEN = "trakt_refresh_token"
    private const val KEY_TRAKT_TOKEN_EXPIRY = "trakt_token_expiry_ms"
    private const val KEY_STREMIO_ADDONS_JSON = "stremio_addons_json"
    private const val KEY_MEDIA_SERVERS_JSON = "media_servers_json"

    // Milestone 1 (v23): Optional OMDb & MDBList API keys for RT / Metascore / Awards
    private const val KEY_OMDB_API_KEY = "omdb_api_key"
    private const val KEY_MDBLIST_API_KEY = "mdblist_api_key"
    // v32: Global Preferred Audio/Subtitle Language & Per-Title Track Memory
    private const val KEY_PREFERRED_AUDIO_LANG = "preferred_audio_lang"
    private const val KEY_PREFERRED_SUB_LANG = "preferred_sub_lang"
    private const val KEY_TITLE_TRACK_MEM_PREFIX = "title_track_mem_"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadTmdbKey(context: Context): String = prefs(context).getString(KEY_TMDB_API_KEY, "")?.trim().orEmpty()
    fun saveTmdbKey(context: Context, key: String) {
        prefs(context).edit().putString(KEY_TMDB_API_KEY, key.trim()).apply()
    }

    fun loadOmdbKey(context: Context): String = prefs(context).getString(KEY_OMDB_API_KEY, "")?.trim().orEmpty()
    fun saveOmdbKey(context: Context, key: String) {
        prefs(context).edit().putString(KEY_OMDB_API_KEY, key.trim()).apply()
    }

    fun loadMdblistKey(context: Context): String = prefs(context).getString(KEY_MDBLIST_API_KEY, "")?.trim().orEmpty()
    fun saveMdblistKey(context: Context, key: String) {
        prefs(context).edit().putString(KEY_MDBLIST_API_KEY, key.trim()).apply()
    }

    fun loadLetterboxdUsername(context: Context): String = prefs(context).getString(KEY_LETTERBOXD_USERNAME, "")?.trim().orEmpty()
    fun saveLetterboxdUsername(context: Context, username: String) {
        val cleaned = username.trim()
            .removePrefix("https://letterboxd.com/")
            .removePrefix("http://letterboxd.com/")
            .removePrefix("letterboxd.com/")
            .trim('/')
            .removePrefix("@")
        prefs(context).edit().putString(KEY_LETTERBOXD_USERNAME, cleaned).apply()
    }

    fun loadDriveAccessToken(context: Context): String = prefs(context).getString(KEY_DRIVE_ACCESS_TOKEN, "")?.trim().orEmpty()
    fun loadDriveTokenExpiryMs(context: Context): Long = prefs(context).getLong(KEY_DRIVE_TOKEN_EXPIRY, 0L)
    fun saveDriveAccessToken(context: Context, token: String, expiryMs: Long = 0L) {
        prefs(context).edit()
            .putString(KEY_DRIVE_ACCESS_TOKEN, token.trim())
            .putLong(KEY_DRIVE_TOKEN_EXPIRY, expiryMs)
            .apply()
    }

    fun loadDriveClientId(context: Context): String = prefs(context).getString(KEY_DRIVE_CLIENT_ID, "")?.trim().orEmpty()
    fun loadDriveClientSecret(context: Context): String = prefs(context).getString(KEY_DRIVE_CLIENT_SECRET, "")?.trim().orEmpty()
    fun loadDriveRefreshToken(context: Context): String = prefs(context).getString(KEY_DRIVE_REFRESH_TOKEN, "")?.trim().orEmpty()
    fun loadDriveFolderId(context: Context): String = prefs(context).getString(KEY_DRIVE_FOLDER_ID, "")?.trim().orEmpty()

    fun saveDriveConfig(
        context: Context,
        accessToken: String,
        clientId: String,
        clientSecret: String,
        refreshToken: String,
        folderId: String
    ) {
        prefs(context).edit()
            .putString(KEY_DRIVE_ACCESS_TOKEN, accessToken.trim())
            .putString(KEY_DRIVE_CLIENT_ID, clientId.trim())
            .putString(KEY_DRIVE_CLIENT_SECRET, clientSecret.trim())
            .putString(KEY_DRIVE_REFRESH_TOKEN, refreshToken.trim())
            .putString(KEY_DRIVE_FOLDER_ID, folderId.trim())
            .apply()
    }

    // Trakt.tv
    fun loadTraktClientId(context: Context): String = prefs(context).getString(KEY_TRAKT_CLIENT_ID, "")?.trim().orEmpty()
    fun loadTraktClientSecret(context: Context): String = prefs(context).getString(KEY_TRAKT_CLIENT_SECRET, "")?.trim().orEmpty()
    fun loadTraktAccessToken(context: Context): String = prefs(context).getString(KEY_TRAKT_ACCESS_TOKEN, "")?.trim().orEmpty()
    fun loadTraktRefreshToken(context: Context): String = prefs(context).getString(KEY_TRAKT_REFRESH_TOKEN, "")?.trim().orEmpty()
    fun loadTraktTokenExpiryMs(context: Context): Long = prefs(context).getLong(KEY_TRAKT_TOKEN_EXPIRY, 0L)

    fun saveTraktConfig(
        context: Context,
        clientId: String,
        clientSecret: String,
        accessToken: String
    ) {
        prefs(context).edit()
            .putString(KEY_TRAKT_CLIENT_ID, clientId.trim())
            .putString(KEY_TRAKT_CLIENT_SECRET, clientSecret.trim())
            .putString(KEY_TRAKT_ACCESS_TOKEN, accessToken.trim())
            .apply()
    }

    fun saveTraktTokens(
        context: Context,
        accessToken: String,
        refreshToken: String,
        expiryMs: Long
    ) {
        prefs(context).edit()
            .putString(KEY_TRAKT_ACCESS_TOKEN, accessToken.trim())
            .putString(KEY_TRAKT_REFRESH_TOKEN, refreshToken.trim())
            .putLong(KEY_TRAKT_TOKEN_EXPIRY, expiryMs)
            .apply()
    }

    // Stremio Addons
    fun loadStremioAddons(context: Context): List<StremioAddon> {
        val raw = prefs(context).getString(KEY_STREMIO_ADDONS_JSON, "").orEmpty()
        return StremioAddonRepository.deserializeAddons(raw)
    }

    fun saveStremioAddons(context: Context, addons: List<StremioAddon>) {
        prefs(context).edit()
            .putString(KEY_STREMIO_ADDONS_JSON, StremioAddonRepository.serializeAddons(addons))
            .apply()
    }

    // Milestone 7 (v29): Self-Hosted Media Servers (Jellyfin / Plex / WebDAV / SMB)
    fun loadMediaServers(context: Context): List<MediaServerConfig> {
        val raw = prefs(context).getString(KEY_MEDIA_SERVERS_JSON, "").orEmpty()
        return MediaServerRepository.deserializeServers(raw)
    }

    fun saveMediaServers(context: Context, servers: List<MediaServerConfig>) {
        prefs(context).edit()
            .putString(KEY_MEDIA_SERVERS_JSON, MediaServerRepository.serializeServers(servers))
            .apply()
    }

    // v32: Global Preferred Audio/Subtitle Language & Per-Title Track Memory
    fun loadPreferredAudioLang(context: Context): String =
        prefs(context).getString(KEY_PREFERRED_AUDIO_LANG, "Auto")?.trim()?.ifBlank { "Auto" } ?: "Auto"

    fun savePreferredAudioLang(context: Context, lang: String) {
        prefs(context).edit().putString(KEY_PREFERRED_AUDIO_LANG, lang.trim().ifBlank { "Auto" }).apply()
    }

    fun loadPreferredSubLang(context: Context): String =
        prefs(context).getString(KEY_PREFERRED_SUB_LANG, "Off")?.trim()?.ifBlank { "Off" } ?: "Off"

    fun savePreferredSubLang(context: Context, lang: String) {
        prefs(context).edit().putString(KEY_PREFERRED_SUB_LANG, lang.trim().ifBlank { "Off" }).apply()
    }

    fun languageNameToIso(lang: String?): String? {
        val clean = lang?.trim()?.lowercase().orEmpty()
        if (clean.isBlank() || clean == "auto" || clean == "off" || clean == "none") return null
        return when {
            clean.startsWith("eng") || clean == "en" -> "en"
            clean.startsWith("hin") || clean == "hi" -> "hi"
            clean.startsWith("jap") || clean == "ja" || clean == "jpn" -> "ja"
            clean.startsWith("kor") || clean == "ko" -> "ko"
            clean.startsWith("spa") || clean == "es" -> "es"
            clean.startsWith("fre") || clean.startsWith("fra") || clean == "fr" -> "fr"
            clean.startsWith("ger") || clean.startsWith("deu") || clean == "de" -> "de"
            clean.length in 2..3 && clean.all { it.isLetter() } -> clean
            else -> null
        }
    }

    fun loadTitleTrackMemory(context: Context, titleId: String): TitleTrackMemory? {
        if (titleId.isBlank()) return null
        val raw = prefs(context).getString(KEY_TITLE_TRACK_MEM_PREFIX + titleId, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            TitleTrackMemory(
                audioLang = obj.optString("audioLang", "").takeIf { it.isNotBlank() },
                subLang = obj.optString("subLang", "").takeIf { it.isNotBlank() },
                subDisabled = obj.optBoolean("subDisabled", false),
                subOffsetMs = obj.optLong("subOffsetMs", 0L),
                speed = obj.optDouble("speed", 1.0).toFloat().coerceIn(0.5f, 2.5f)
            )
        }.getOrNull()
    }

    fun saveTitleTrackMemory(context: Context, titleId: String, memory: TitleTrackMemory) {
        if (titleId.isBlank()) return
        val obj = JSONObject().apply {
            if (!memory.audioLang.isNullOrBlank()) put("audioLang", memory.audioLang)
            if (!memory.subLang.isNullOrBlank()) put("subLang", memory.subLang)
            put("subDisabled", memory.subDisabled)
            put("subOffsetMs", memory.subOffsetMs)
            put("speed", memory.speed.toDouble())
        }
        prefs(context).edit().putString(KEY_TITLE_TRACK_MEM_PREFIX + titleId, obj.toString()).apply()
    }
}
