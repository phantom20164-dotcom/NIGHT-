package com.nightai.app

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

class NightVoiceChatController(
    context: Context,
    private val aiController: NightAIController,
    private val onUserText: (String) -> Unit,
    private val onAIResponse: (NightFormattedResponse) -> Unit,
    private val onVoiceError: (String) -> Unit = {}
) {

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main
    )

    private var voiceLanguageTag = "hi-IN"
    private var isClosed = false

    private val voiceManager = NightVoiceManager(
        context = context,

        onSpeechResult = { recognizedText ->
            handleRecognizedText(recognizedText)
        },

        onError = { error ->
            if (!isClosed) {
                onVoiceError(error)
            }
        }
    )

    fun startVoiceChat(
        languageTag: String = "hi-IN"
    ) {
        if (isClosed) return

        voiceLanguageTag = languageTag
        voiceManager.startListening(languageTag)
    }

    fun stopListening() {
        if (isClosed) return

        voiceManager.stopListening()
    }

    private fun handleRecognizedText(text: String) {
        if (isClosed || text.isBlank()) return

        onUserText(text)

        scope.launch {
            try {
                val response = aiController.ask(text)

                if (isClosed) return@launch

                onAIResponse(response)

                if (response.content.isNotBlank()) {
                    voiceManager.speak(
                        message = response.content,
                        languageTag = voiceLanguageTag
                    )
                }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                if (!isClosed) {
                    onVoiceError(
                        e.message ?: "Voice chat में समस्या हुई।"
                    )
                }
            }
        }
    }

    fun stopSpeaking() {
        if (isClosed) return

        voiceManager.stopSpeaking()
    }

    fun cancelListening() {
        if (isClosed) return

        voiceManager.cancelListening()
    }

    fun shutdown() {
        if (isClosed) return

        isClosed = true
        voiceManager.shutdown()
        scope.cancel()
    }
}
