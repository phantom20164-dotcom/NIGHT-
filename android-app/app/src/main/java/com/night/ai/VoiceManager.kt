package com.night.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class VoiceManager(
    private val context: Context,
    private val onResult: (String) -> Unit,
    private val onStatus: (String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var retryCount = 0
    private var active = false

    fun startListening() {
        active = true
        retryCount = 0
        begin()
    }

    fun stopListening() {
        active = false
        handler.removeCallbacksAndMessages(null)
        releaseRecognizer()
    }

    private fun releaseRecognizer() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    private fun begin() {
        if (!active) return
        releaseRecognizer()

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onStatus("इस फोन में स्पीच रिकग्निशन उपलब्ध नहीं है")
            return
        }

        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    retryCount = 0
                    onStatus("सुन रही हूँ…")
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!text.isNullOrBlank()) onResult(text)
                    handler.postDelayed({ begin() }, 700L)
                }

                override fun onError(error: Int) {
                    when (error) {
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                        SpeechRecognizer.ERROR_CLIENT -> {
                            if (retryCount < 3) {
                                retryCount++
                                onStatus("माइक बिज़ी है, दोबारा कोशिश कर रही हूँ…")
                                handler.postDelayed({ begin() }, 1500L)
                            } else {
                                onStatus("माइक किसी और ऐप के पास है। वॉइस टाइपिंग बंद करो।")
                            }
                        }
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            onStatus("माइक की अनुमति दो")
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            handler.postDelayed({ begin() }, 500L)
                        else -> onStatus("आवाज़ में दिक्कत आई, फिर से कोशिश करो")
                    }
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer?.startListening(intent)
    }
}
