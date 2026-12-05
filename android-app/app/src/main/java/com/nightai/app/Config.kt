package com.nightai.app

import android.content.Context

object Config {

    private const val PREFS = "night_prefs"

    private const val KEY_SERVER_URL = "server_url"
    private const val KEY_TOKEN = "token"

    private fun preferences(context: Context) =
        context.getSharedPreferences(
            PREFS,
            Context.MODE_PRIVATE
        )

    fun serverUrl(context: Context): String {
        return preferences(context)
            .getString(KEY_SERVER_URL, "")
            .orEmpty()
    }

    fun token(context: Context): String {
        return preferences(context)
            .getString(KEY_TOKEN, "")
            .orEmpty()
    }

    fun save(
        context: Context,
        url: String,
        token: String
    ) {
        preferences(context)
            .edit()
            .putString(
                KEY_SERVER_URL,
                url.trim().trimEnd('/')
            )
            .putString(
                KEY_TOKEN,
                token.trim()
            )
            .apply()
    }

    fun isReady(context: Context): Boolean {
        val url = serverUrl(context)
        val token = token(context)

        return url.startsWith("https://") &&
                token.isNotBlank()
    }

    fun clear(context: Context) {
        preferences(context)
            .edit()
            .remove(KEY_SERVER_URL)
            .remove(KEY_TOKEN)
            .apply()
    }
}
