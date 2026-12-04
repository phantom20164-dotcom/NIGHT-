package com.nightai.app

import android.content.Context

class OfflineAssistantController(context: Context) {

    private val memory = OfflineConversationMemory(context)
    private val voice = OfflineVoiceSettings(context)

    fun processMessage(message: String): String {

        if (message.isBlank()) {
            return "कृपया कुछ बोलिए।"
        }

        val language = LanguageManager.detectLanguage(message)

        val selectedLanguage = when (language) {
            LanguageMode.HINDI -> VoiceLanguage.HINDI
            LanguageMode.ENGLISH -> VoiceLanguage.ENGLISH
            LanguageMode.JAPANESE -> VoiceLanguage.JAPANESE
        }

        memory.saveLastMessage(message)
        memory.saveLanguage(selectedLanguage)

        voice.setLanguage(selectedLanguage)

        val response = OfflineResponseBuilder.respond(message)

        voice.speak(response)

        return response
    }

    fun selectVoice(gender: VoiceGender) {
        voice.setGender(gender)
    }

    fun close() {
        voice.close()
    }
}
