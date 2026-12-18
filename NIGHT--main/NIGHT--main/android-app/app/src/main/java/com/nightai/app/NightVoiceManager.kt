package com.nightai.app

import android.content.Context
import android.content.Intent
import android.os.Build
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

    private var languageTag = "hi-IN"
    private var listening = false
    private var isShutdown = false

    init {
        textToSpeech = TextToSpeech(appContext, this)
    }

    fun startListening(languageTag: String = "hi-IN") {
        if (isShutdown) {
            onError("Voice Manager बंद है।")
            return
        }

        this.languageTag = languageTag

        try {
            stopRecognizer()

            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                onError("Speech Recognition उपलब्ध नहीं है।")
                return
            }

            val recognizer =
                if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    SpeechRecognizer.isOnDeviceRecognitionAvailable(
                        appContext
                    )
                ) {
                    try {
                        SpeechRecognizer.createOnDeviceSpeechRecognizer(
                            appContext
                        )
                    } catch (_: Exception) {
                        SpeechRecognizer.createSpeechRecognizer(
                            appContext
                        )
                    }
                } else {
                    SpeechRecognizer.createSpeechRecognizer(
                        appContext
                    )
                }

            speechRecognizer = recognizer
            recognizer.setRecognitionListener(this)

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
                    RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                    languageTag
                )

                putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    true
                )

                putExtra(
                    RecognizerIntent.EXTRA_MAX_RESULTS,
                    3
                )

                putExtra(
                    RecognizerIntent.EXTRA_PREFER_OFFLINE,
                    true
                )
            }

            recognizer.startListening(intent)

        } catch (e: Exception) {
            listening = false
            onError(
                e.message ?: "आवाज़ सुनने में समस्या हुई।"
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
        if (message.isBlank() || isShutdown) return

        val tts = textToSpeech

        if (tts == null || !ttsReady) {
            onError("Voice Output तैयार नहीं है।")
            return
        }

        try {
            val locale = Locale.forLanguageTag(languageTag)

            val result = tts.setLanguage(locale)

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

        } catch (e: Exception) {
            onError(
                e.message ?: "Voice Output में समस्या हुई।"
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
        if (isShutdown) return

        isShutdown = true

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
        listening = false
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS

        if (!ttsReady) {
            onError("Text-to-Speech शुरू नहीं हो सका।")
        }
    }

    override fun onReadyForSpeech(params: Bundle?) {
        listening = true
    }

    override fun onBeginningOfSpeech() {}

    override fun onRmsChanged(rmsdB: Float) {}

    override fun onBufferReceived(buffer: ByteArray?) {}

    override fun onEndOfSpeech() {
        listening = false
    }

    override fun onError(error: Int) {
        listening = false

        val message = when (error) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "Microphone Permission दें।"

            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "Speech Service का Network उपलब्ध नहीं है।"

            SpeechRecognizer.ERROR_NO_MATCH ->
                "आवाज़ समझ नहीं आई। दोबारा बोलें।"

            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                "कोई आवाज़ नहीं मिली।"

            else ->
                "Speech Recognition Error: $error"
        }

        onError(message)
    }

    override fun onResults(results: Bundle?) {
        listening = false

        val matches = results?.getStringArrayList(
            SpeechRecognizer.RESULTS_RECOGNITION
        )

        val text = matches?.firstOrNull()?.trim()

        if (!text.isNullOrBlank()) {
            onSpeechResult(text)
        } else {
            onError("आवाज़ से कोई Text नहीं मिला।")
        }
    }

    override fun onPartialResults(
        partialResults: Bundle?
    ) {}

    override fun onEvent(
        eventType: Int,
        params: Bundle?
    ) {}
}
