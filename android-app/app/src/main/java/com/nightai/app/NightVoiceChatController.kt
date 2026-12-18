package com.nightai.app

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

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

    private val voiceManager = NightVoiceManager(
        context = context,
        onSpeechResult = { recognizedText ->
            handleRecognizedText(recognizedText)
        },
        onError = { error ->
            onVoiceError(error)
        }
    )

    fun startVoiceChat(languageTag: String = "hi-IN") {
        voiceManager.startListening(languageTag)
    }

    fun stopListening() {
        voiceManager.stopListening()
    }

    private fun handleRecognizedText(text: String) {
        if (text.isBlank()) return

        onUserText(text)

        scope.launch {
            try {
                val response = aiController.ask(text)

                onAIResponse(response)

                if (response.content.isNotBlank()) {
                    voiceManager.speak(response.content)
                }
            } catch (exception: Exception) {
                onVoiceError(
                    exception.message ?: "Voice chat में समस्या हुई।"
                )
            }
        }
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun cancelListening() {
        voiceManager.cancelListening()
    }

    fun shutdown() {
        voiceManager.shutdown()
        scope.cancel()
    }
}

