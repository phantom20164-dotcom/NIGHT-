package com.nightai.app

import android.content.Context
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

class NightVoiceManager(
    context: Context,
    private val onSpeechResult: (String) -> Unit,
    private val onError: (String) -> Unit = {}
) : RecognitionListener, TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null

    @Volatile
    private var ttsReady = false

    @Volatile
    private var closed = false

    init {
        textToSpeech = TextToSpeech(appContext, this)
    }

    fun startListening(languageTag: String = "hi-IN") {
        if (closed) return

        try {
            stopRecognizer()

            val selection = NightSpeechMode.select(appContext)

            if (selection == null) {
                onError("Speech Recognition उपलब्ध नहीं है।")
                return
            }

            speechRecognizer = selection.recognizer
            speechRecognizer?.setRecognitionListener(this)

            val intent = NightSpeechMode.createIntent(
                appContext,
                selection.mode
            ).apply {
                putExtra(
                    android.speech.RecognizerIntent.EXTRA_LANGUAGE,
                    languageTag
                )
                putExtra(
                    android.speech.RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                    languageTag
                )
            }

            speechRecognizer?.startListening(intent)

        } catch (e: Exception) {
            stopRecognizer()
            reportError(
                e.message ?: "Voice Recognition शुरू नहीं हुआ।"
            )
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
            reportError("Listening बंद नहीं हो सका।")
        }
    }

    fun cancelListening() {
        stopRecognizer()
    }

    fun speak(
        message: String,
        languageTag: String = "hi-IN"
    ) {
        if (closed || message.isBlank()) return

        val tts = textToSpeech

        if (tts == null || !ttsReady) {
            reportError("Voice Output तैयार नहीं है।")
            return
        }

        try {
            val result = tts.setLanguage(
                Locale.forLanguageTag(languageTag)
            )

            if (
                result == TextToSpeech.LANG_MISSING_DATA ||
                result == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                reportError("Voice Language Data उपलब्ध नहीं है।")
                return
            }

            tts.speak(
                message,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "NIGHT_AI_RESPONSE"
            )

        } catch (e: Exception) {
            reportError("Voice Output में समस्या हुई।")
        }
    }

    fun stopSpeaking() {
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        if (closed) return

        closed = true
        stopRecognizer()

        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }

        textToSpeech = null
        ttsReady = false
    }

    private fun stopRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }

        speechRecognizer = null
    }

    private fun reportError(message: String) {
        if (!closed) onError(message)
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS

        if (!ttsReady) {
            reportError("Text-to-Speech शुरू नहीं हो सका।")
        }
    }

    override fun onReadyForSpeech(params: Bundle?) {}

    override fun onBeginningOfSpeech() {}

    override fun onRmsChanged(rmsdB: Float) {}

    override fun onBufferReceived(buffer: ByteArray?) {}

    override fun onEndOfSpeech() {}

    override fun onError(error: Int) {
        reportError("Speech Recognition Error: $error")
    }

    override fun onResults(results: Bundle?) {
        if (closed) return

        val result = results?.getStringArrayList(
            SpeechRecognizer.RESULTS_RECOGNITION
        )?.firstOrNull()?.trim()

        if (!result.isNullOrBlank()) {
            onSpeechResult(result)
        } else {
            reportError("आवाज़ से टेक्स्ट नहीं मिला।")
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {}

    override fun onEvent(
        eventType: Int,
        params: Bundle?
    ) {}
}

