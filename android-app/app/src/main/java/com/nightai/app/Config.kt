package com.nightai.app

import android.content.Context

object Config {
    fun serverUrl(c: Context): String = ServerPrefs.getUrl(c)

    fun token(c: Context): String = ServerPrefs.getToken(c)

    fun save(c: Context, url: String, token: String) =
        ServerPrefs.save(c, url, token)

    fun isReady(c: Context): Boolean =
        serverUrl(c).startsWith("https://") && token(c).isNotBlank()
}
