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

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    @Volatile
    private var ttsReady = false

    @Volatile
    private var closed = false

    private var languageTag = "hi-IN"

    init {
        tts = TextToSpeech(appContext, this)
    }

    fun startListening(languageTag: String = "hi-IN") {
        if (closed) return

        this.languageTag = languageTag

        try {
            stopRecognizer()

            val selection = NightSpeechMode.select(appContext)

            if (selection == null) {
                onError("Speech Recognition उपलब्ध नहीं है।")
                return
            }

            recognizer = selection.recognizer
            recognizer?.setRecognitionListener(this)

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

            recognizer?.startListening(intent)

        } catch (e: Exception) {
            stopRecognizer()
            reportError(e.message ?: "Voice Recognition शुरू नहीं हुआ।")
        }
    }

    fun stopListening() {
        try {
            recognizer?.stopListening()
        } catch (e: Exception) {
            reportError("Listening बंद नहीं हो सका।")
        }
    }

    fun cancelListening() {
        stopRecognizer()
    }

    fun speak(
        message: String,
        languageTag: String = this.languageTag
    ) {
        if (closed || message.isBlank()) return

        val engine = tts

        if (engine == null || !ttsReady) {
            reportError("Voice Output अभी तैयार नहीं है।")
            return
        }

        try {
            val result = engine.setLanguage(
                Locale.forLanguageTag(languageTag)
            )

            if (
                result == TextToSpeech.LANG_MISSING_DATA ||
                result == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                reportError("इस भाषा का Voice Data उपलब्ध नहीं है।")
                return
            }

            engine.speak(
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
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        if (closed) return

        closed = true
        stopRecognizer()

        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }

        tts = null
        ttsReady = false
    }

    private fun stopRecognizer() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        }

        recognizer = null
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
        val message = when (error) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "Microphone Permission दें।"

            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "Speech Network उपलब्ध नहीं है।"

            SpeechRecognizer.ERROR_NO_MATCH ->
                "आवाज़ समझ नहीं आई।"

            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                "कोई आवाज़ नहीं मिली।"

            else -> "Speech Recognition Error: $error"
        }

        reportError(message)
    }

    override fun onResults(results: Bundle?) {
        if (closed) return

        val result = results
            ?.getStringArrayList(
                SpeechRecognizer.RESULTS_RECOGNITION
            )
            ?.firstOrNull()
            ?.trim()

        if (!result.isNullOrBlank()) {
            onSpeechResult(result)
        } else {
            reportError("आवाज़ से कोई टेक्स्ट नहीं मिला।")
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {}

    override fun onEvent(
        eventType: Int,
        params: Bundle?
    ) {}
}
