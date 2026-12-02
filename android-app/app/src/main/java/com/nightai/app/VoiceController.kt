package com.nightai.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class VoiceController(private val ctx: Context) {
    var handsFree = false
    var onPartial: (String) -> Unit = {}
    var onFinal: (String) -> Unit = {}
    var onListening: (Boolean) -> Unit = {}
    var onError: (String) -> Unit = {}

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var listening = false

    init {
        tts = TextToSpeech(ctx) { status ->
            main.post {
                val engine = tts

                if (status == TextToSpeech.SUCCESS && engine != null) {
                    engine.language = Locale("hi", "IN")

                    engine.setOnUtteranceProgressListener(
                        object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {}

                            override fun onDone(utteranceId: String?) {
                                main.post {
                                    resumeIfHandsFree()
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                main.post {
                                    resumeIfHandsFree()
                                }
                            }
                        }
                    )

                    ttsReady = true
                }
            }
        }
    }

    private fun resumeIfHandsFree() {
        if (handsFree && !listening) {
            startListening()
        }
    }

    fun speak(text: String) {
        val clean = text
            .replace(Regex("[*#_`>]"), "")
            .take(3500)

        if (!ttsReady) {
            main.post {
                resumeIfHandsFree()
            }
            return
        }

        tts?.speak(
            clean,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "night-reply"
        )
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            onError("इस फोन पर आवाज़ पहचान उपलब्ध नहीं है।")
            return
        }

        stopListening()
        tts?.stop()

        val r = SpeechRecognizer.createSpeechRecognizer(ctx)

        r.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    listening = true
                    onListening(true)
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType: Int, params: Bundle?) {}

                override fun onPartialResults(partialResults: Bundle?) {
                    partialResults
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )
                        ?.firstOrNull()
                        ?.let(onPartial)
                }

                override fun onResults(results: Bundle?) {
                    listening = false
                    onListening(false)

                    val text = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )
                        ?.firstOrNull()
                        .orEmpty()

                    if (text.isNotBlank()) {
                        onFinal(text)
                    }
                }

                override fun onError(error: Int) {
                    listening = false
                    onListening(false)

                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {}

                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            onError("माइक की अनुमति दें।")

                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            onError("आवाज़ पहचान के लिए इंटरनेट जाँचें।")

                        else ->
                            onError("आवाज़ सुनने में दिक्कत (कोड $error)।")
                    }
                }
            }
        )

        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            .putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                "hi-IN"
            )
            .putExtra(
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                true
            )

        recognizer = r
        r.startListening(i)
    }

    fun stopListening() {
        recognizer?.runCatching {
            cancel()
            destroy()
        }

        recognizer = null

        if (listening) {
            listening = false
            onListening(false)
        }
    }

    fun destroy() {
        stopListening()

        tts?.runCatching {
            stop()
            shutdown()
        }

        tts = null
    }
}
