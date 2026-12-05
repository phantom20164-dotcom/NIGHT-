package com.nightai.app

import android.content.Context
import android.os.Build
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech

internal object OfflineVoiceCapability {

    data class Report(
        val recognitionAvailable: Boolean,
        val onDeviceRecognitionAvailable: Boolean,
        val hindiOfflineTtsAvailable: Boolean,
        val message: String
    )

    fun inspect(
        context: Context,
        tts: TextToSpeech? = null
    ): Report {

        val recognitionAvailable =
            try {
                SpeechRecognizer.isRecognitionAvailable(context)
            } catch (_: Exception) {
                false
            }

        val onDeviceAvailable =
            try {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            } catch (_: Exception) {
                false
            }

        val hindiTtsAvailable =
            try {
                tts?.voices?.any { voice ->
                    voice.locale.language == "hi" &&
                        !voice.isNetworkConnectionRequired &&
                        !voice.features.contains(
                            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED
                        )
                } == true
            } catch (_: Exception) {
                false
            }

        val message = buildString {

            appendLine("NIGHT Voice System Status")

            appendLine(
                "Speech Recognition: " +
                    if (recognitionAvailable) "Available"
                    else "Unavailable"
            )

            appendLine(
                "On-device Recognition: " +
                    if (onDeviceAvailable) "Available"
                    else "Unavailable"
            )

            appendLine(
                "Offline Hindi TTS: " +
                    if (hindiTtsAvailable) "Available"
                    else "Not confirmed"
            )

            if (!onDeviceAvailable) {
                appendLine(
                    "Offline speech recognition needs a supported on-device engine."
                )
            }

            if (!hindiTtsAvailable) {
                appendLine(
                    "Install an offline Hindi voice in phone TTS settings."
                )
            }
        }

        return Report(
            recognitionAvailable = recognitionAvailable,
            onDeviceRecognitionAvailable = onDeviceAvailable,
            hindiOfflineTtsAvailable = hindiTtsAvailable,
            message = message.trim()
        )
    }
}
