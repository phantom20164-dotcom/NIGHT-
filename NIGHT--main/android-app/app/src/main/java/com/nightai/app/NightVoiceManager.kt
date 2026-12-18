package com.nightai.app

import android.content.Context
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

class NightVoiceManager(
    context: Context,
    private val onSpeechResult: (String) -> Unit,
    onError: (String) -> Unit = {}
) : RecognitionListener, TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val errorCallback = onError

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
            stopRecognizer()

            val selection = NightSpeechMode.select(appContext)

            if (selection == null) {
                errorCallback(
                    "इस डिवाइस पर Speech Recognition उपलब्ध नहीं है।"
                )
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
                putExtra(
                    android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    true
                )
            }

            speechRecognizer?.startListening(intent)

        } catch (exception: Exception) {
            errorCallback(
                exception.message ?: "आवाज़ सुनने में समस्या हुई।"
            )
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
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
            errorCallback("Voice Output अभी तैयार नहीं है।")
            return
        }

        try {
            val locale = Locale.forLanguageTag(languageTag)
            val result = tts.setLanguage(locale)

            if (
                result == TextToSpeech.LANG_MISSING_DATA ||
                result == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                errorCallback(
                    "चुनी गई भाषा का Voice Data उपलब्ध नहीं है।"
                )
                return
            }

            tts.speak(
                message,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "NIGHT_AI_RESPONSE"
            )

        } catch (exception: Exception) {
            errorCallback(
                exception.message ?: "Voice Output में समस्या हुई।"
            )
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

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS

        if (!ttsReady && !closed) {
            errorCallback(
                "Text-to-Speech शुरू नहीं हो सका।"
            )
        }
    }

    override fun onReadyForSpeech(
        params: android.os.Bundle?
    ) {}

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
                "आवाज़ समझ नहीं आई। दोबारा बोलें।"

            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                "कोई आवाज़ नहीं मिली।"

            else ->
                "Speech Recognition Error: $error"
        }

        errorCallback(message)
    }

    override fun onResults(
        results: android.os.Bundle?
    ) {
        val matches = results?.getStringArrayList(
            SpeechRecognizer.RESULTS_RECOGNITION
        )

        val recognizedText = matches?.firstOrNull()?.trim()

        if (!recognizedText.isNullOrBlank()) {
            onSpeechResult(recognizedText)
        } else {
            errorCallback("आवाज़ से कोई Text नहीं मिला।")
        }
    }

    override fun onPartialResults(
        partialResults: android.os.Bundle?
    ) {}

    override fun onEvent(
        eventType: Int,
        params: android.os.Bundle?
    ) {}
}
