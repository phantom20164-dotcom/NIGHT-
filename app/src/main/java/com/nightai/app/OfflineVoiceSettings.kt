package com.nightai.app

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

enum class VoiceGender {
    MALE,
    FEMALE
}

enum class VoiceLanguage {
    HINDI,
    ENGLISH,
    JAPANESE
}

class OfflineVoiceSettings(
    private val context: Context
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ready = false

    var gender = VoiceGender.FEMALE
    var language = VoiceLanguage.HINDI

    init {
        tts = TextToSpeech(context, this)
    }

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            applyLanguage()
        }
    }

    fun setGender(value: VoiceGender) {
        gender = value
        applyLanguage()
    }

    fun setLanguage(value: VoiceLanguage) {
        language = value
        applyLanguage()
    }

    private fun applyLanguage() {
        val locale = when (language) {
            VoiceLanguage.HINDI -> Locale("hi", "IN")
            VoiceLanguage.ENGLISH -> Locale("en", "IN")
            VoiceLanguage.JAPANESE -> Locale.JAPANESE
        }

        tts?.language = locale

        // Actual voice availability depends on the
        // installed TTS engine and voice data.
        val voices = tts?.voices ?: return

        val matchingVoice = voices.firstOrNull {
            it.locale.language == locale.language &&
            it.name.contains(
                if (gender == VoiceGender.MALE) "male"
                else "female",
                ignoreCase = true
            )
        }

        if (matchingVoice != null) {
            tts?.voice = matchingVoice
        }
    }

    fun speak(text: String) {
        if (ready) {
            applyLanguage()
            tts?.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "night_ai_voice"
            )
        }
    }

    fun close() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
