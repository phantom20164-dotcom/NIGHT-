package com.nightai.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

internal object NightSpeechMode {

    enum class Mode {
        OFFLINE,
        SYSTEM_DEFAULT
    }

    data class Selection(
        val recognizer: SpeechRecognizer,
        val mode: Mode
    )

    fun select(context: Context): Selection? {

        return try {

            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {

                try {
                    Selection(
                        recognizer =
                            SpeechRecognizer.createOnDeviceSpeechRecognizer(context),
                        mode = Mode.OFFLINE
                    )
                } catch (_: Exception) {

                    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                        return null
                    }

                    Selection(
                        recognizer =
                            SpeechRecognizer.createSpeechRecognizer(context),
                        mode = Mode.SYSTEM_DEFAULT
                    )
                }

            } else {

                if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                    return null
                }

                Selection(
                    recognizer =
                        SpeechRecognizer.createSpeechRecognizer(context),
                    mode = Mode.SYSTEM_DEFAULT
                )
            }

        } catch (_: Exception) {
            null
        }
    }

    fun createIntent(
        context: Context,
        mode: Mode
    ): Intent {

        return Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                "hi-IN"
            )

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                "hi-IN"
            )

            putExtra(
                RecognizerIntent.EXTRA_MAX_RESULTS,
                3
            )

            putExtra(
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                false
            )

            putExtra(
                RecognizerIntent.EXTRA_PREFER_OFFLINE,
                mode == Mode.OFFLINE
            )

            putExtra(
                RecognizerIntent.EXTRA_CALLING_PACKAGE,
                context.packageName
            )
        }
    }
}
 
