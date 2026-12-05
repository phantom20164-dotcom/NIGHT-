package com.nightai.app

import android.content.Context

object ServerPrefs {
    private const val FILE = "night_server_prefs"
    private const val KEY_URL = "server_url"
    private const val KEY_TOKEN = "app_token"
    const val DEFAULT_URL = "https://night-xi-flame.vercel.app"

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun getUrl(context: Context): String =
        prefs(context).getString(KEY_URL, DEFAULT_URL).orEmpty()

    fun getToken(context: Context): String =
        prefs(context).getString(KEY_TOKEN, "").orEmpty()

    fun save(context: Context, url: String, token: String) {
        val cleanUrl = url.trim().trimEnd('/')
        prefs(context).edit()
            .putString(KEY_URL, cleanUrl)
            .putString(KEY_TOKEN, token.trim())
            .apply()
    }
}
