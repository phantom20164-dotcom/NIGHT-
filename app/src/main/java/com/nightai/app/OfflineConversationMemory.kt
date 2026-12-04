package com.nightai.app

import android.content.Context

class OfflineConversationMemory(context: Context) {

    private val prefs = context.getSharedPreferences(
        "night_ai_offline_memory",
        Context.MODE_PRIVATE
    )

    fun saveLastMessage(message: String) {
        prefs.edit()
            .putString("last_message", message)
            .apply()
    }

    fun getLastMessage(): String {
        return prefs.getString("last_message", "") ?: ""
    }

    fun saveLanguage(language: VoiceLanguage) {
        prefs.edit()
            .putString("language", language.name)
            .apply()
    }

    fun getLanguage(): VoiceLanguage {
        val saved = prefs.getString(
            "language",
            VoiceLanguage.HINDI.name
        )

        return runCatching {
            VoiceLanguage.valueOf(saved ?: "HINDI")
        }.getOrDefault(VoiceLanguage.HINDI)
    }

    fun clearMemory() {
        prefs.edit().clear().apply()
    }
}
