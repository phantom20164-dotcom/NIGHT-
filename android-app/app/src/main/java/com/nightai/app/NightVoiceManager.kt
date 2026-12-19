package com.nightai.app

import android.content.Context
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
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

    private var closed = false

    init {
        textToSpeech = TextToSpeech(appContext, this)
    }

    fun startListening(languageTag: String = "hi-IN") {
        if (closed) return

        try {
            speechRecognizer?.destroy()
            speechRecognizer = null

            val selection = NightSpeechMode.select(appContext)

            if (selection == null) {
                onError("Speech Recognition उपलब्ध नहीं है।")
                return
            }

            val recognizer = selection.recognizer
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(this)

            val intent = NightSpeechMode.createIntent(
                appContext,
                selection.mode
            )

            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                languageTag
            )

            recognizer.startListening(intent)

        } catch (e: Exception) {
            onError(
                e.message ?: "आवाज़ सुनने में समस्या हुई।"
            )
        }
    }

    fun stopListening() {
        if (!closed) {
            speechRecognizer?.stopListening()
        }
    }

    fun cancelListening() {
        if (!closed) {
            speechRecognizer?.cancel()
        }
    }

    fun speak(
        message: String,
        languageTag: String = "hi-IN"
    ) {
        if (closed || message.isBlank()) return

        val tts = textToSpeech

        if (tts == null || !ttsReady) {
            onError("Voice output अभी तैयार नहीं है।")
            return
        }

        val result = tts.setLanguage(
            Locale.forLanguageTag(languageTag)
        )

        if (
            result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            onError("इस भाषा का Voice Data उपलब्ध नहीं है।")
            return
        }

        tts.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "NIGHT_AI_RESPONSE"
        )
    }

    fun stopSpeaking() {
        textToSpeech?.stop()
    }

    fun shutdown() {
        if (closed) return

        closed = true

        speechRecognizer?.destroy()
        speechRecognizer = null

        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null

        ttsReady = false
    }

    override fun onInit(status: Int) {
        if (closed) return

        ttsReady = status == TextToSpeech.SUCCESS

        if (!ttsReady) {
            onError("Text-to-Speech शुरू नहीं हो सका।")
        }
    }

    override fun onReadyForSpeech(params: Bundle?) {}

    override fun onBeginningOfSpeech() {}

    override fun onRmsChanged(rmsdB: Float) {}

    override fun onBufferReceived(buffer: ByteArray?) {}

    override fun onEndOfSpeech() {}

    override fun onError(error: Int) {
        if (!closed) {
            onError("Speech Recognition Error: $error")
        }
    }

    override fun onResults(results: Bundle?) {
        if (closed) return

        val recognizedText = results
            ?.getStringArrayList(
                SpeechRecognizer.RESULTS_RECOGNITION
            )
            ?.firstOrNull()
            ?.trim()

        if (!recognizedText.isNullOrBlank()) {
            onSpeechResult(recognizedText)
        } else {
            onError("आवाज़ से कोई टेक्स्ट नहीं मिला।")
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {}

    override fun onEvent(eventType: Int, params: Bundle?) {}
}
