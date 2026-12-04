package com.nightai.app

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class OfflineVoiceSettings(
    private val context: Context
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context, this)
    }

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        setHindiVoice()
    }

    fun setHindiVoice() {
        setLanguage(Locale("hi", "IN"))
    }

    fun setEnglishVoice() {
        setLanguage(Locale.US)
    }

    fun setJapaneseVoice() {
        setLanguage(Locale.JAPAN)
    }

    private fun setLanguage(locale: Locale) {
        if (!ready) return
        tts?.language = locale
    }

    fun speak(text: String) {
        if (!ready || text.isBlank()) return

        tts?.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "night_ai_voice"
        )
    }

    fun stop() {
        tts?.stop()
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
