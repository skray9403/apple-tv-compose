package com.appletv.clone.data

import android.content.Context

object BackendPreferences {
    private const val PREFS_NAME = "apple_tv_backend_prefs"
    private const val KEY_TMDB_API_KEY = "tmdb_api_key"
    private const val KEY_LETTERBOXD_USERNAME = "letterboxd_username"

    fun loadTmdbKey(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_TMDB_API_KEY, "")?.trim().orEmpty()
    }

    fun saveTmdbKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TMDB_API_KEY, key.trim())
            .apply()
    }

    fun loadLetterboxdUsername(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LETTERBOXD_USERNAME, "")?.trim().orEmpty()
    }

    fun saveLetterboxdUsername(context: Context, username: String) {
        val cleaned = username.trim()
            .removePrefix("https://letterboxd.com/")
            .removePrefix("http://letterboxd.com/")
            .removePrefix("letterboxd.com/")
            .trim('/')
            .removePrefix("@")
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LETTERBOXD_USERNAME, cleaned)
            .apply()
    }
}
