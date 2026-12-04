package com.nightai.app

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class OfflineSpeech(
    context: Context
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? =
        TextToSpeech(context.applicationContext, this)

    private var ready = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("hi", "IN"))
            ready = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    fun speak(message: String) {
        if (ready && message.isNotBlank()) {
            tts?.speak(
                message,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "NIGHT_AI_OFFLINE"
            )
        }
    }

    fun stop() {
        tts?.stop()
    }

    fun close() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
