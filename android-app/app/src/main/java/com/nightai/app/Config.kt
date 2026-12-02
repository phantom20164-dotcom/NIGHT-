package com.nightai.app

import android.content.Context

object Config {
    private const val PREFS = "night_prefs"

    private fun p(c: Context) =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun serverUrl(c: Context): String =
        p(c).getString("server_url", "").orEmpty()

    fun token(c: Context): String =
        p(c).getString("token", "").orEmpty()

    fun save(c: Context, url: String, token: String) {
        p(c).edit()
            .putString("server_url", url.trim().trimEnd('/'))
            .putString("token", token.trim())
            .apply()
    }

    fun isReady(c: Context): Boolean =
        serverUrl(c).startsWith("https://") &&
        token(c).isNotBlank()
}
