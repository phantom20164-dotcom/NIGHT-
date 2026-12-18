package com.nightai.app

import android.content.Context
import android.content.Intent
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

    init {
        textToSpeech = TextToSpeech(appContext, this)

        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            speechRecognizer =
                SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer?.setRecognitionListener(this)
        } else {
            onError("इस डिवाइस पर Speech Recognition उपलब्ध नहीं है।")
        }
    }

    fun startListening(languageTag: String = "hi-IN") {
        val recognizer = speechRecognizer

        if (recognizer == null) {
            onError("Speech Recognition शुरू नहीं हो सका।")
            return
        }

        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                languageTag
            )
            putExtra(
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                true
            )
        }

        try {
            recognizer.startListening(intent)
        } catch (exception: Exception) {
            onError(
                exception.message ?: "आवाज़ सुनने में समस्या हुई।"
            )
        }
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
    }

    fun cancelListening() {
        speechRecognizer?.cancel()
    }

    fun speak(
        message: String,
        languageTag: String = "hi-IN"
    ) {
        if (message.isBlank()) return

        val tts = textToSpeech

        if (tts == null || !ttsReady) {
            onError("Voice output अभी तैयार नहीं है।")
            return
        }

        val locale = Locale.forLanguageTag(languageTag)
        val result = tts.setLanguage(locale)

        if (
            result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            onError("चुनी गई भाषा का Voice Data उपलब्ध नहीं है।")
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
        speechRecognizer?.destroy()
        speechRecognizer = null

        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null

        ttsReady = false
    }

    override fun onInit(status: Int) {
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
        onError("Speech Recognition Error: $error")
    }

    override fun onResults(results: Bundle?) {
        val matches = results?.getStringArrayList(
            SpeechRecognizer.RESULTS_RECOGNITION
        )

        val recognizedText = matches?.firstOrNull()?.trim()

        if (!recognizedText.isNullOrBlank()) {
            onSpeechResult(recognizedText)
        } else {
            onError("आवाज़ से कोई टेक्स्ट नहीं मिला।")
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}
