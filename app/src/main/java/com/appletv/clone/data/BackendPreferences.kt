package com.appletv.clone.data

import android.content.Context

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

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadTmdbKey(context: Context): String = prefs(context).getString(KEY_TMDB_API_KEY, "")?.trim().orEmpty()
    fun saveTmdbKey(context: Context, key: String) {
        prefs(context).edit().putString(KEY_TMDB_API_KEY, key.trim()).apply()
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
}
