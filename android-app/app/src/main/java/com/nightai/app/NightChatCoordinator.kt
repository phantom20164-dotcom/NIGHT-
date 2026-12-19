
package com.nightai.app

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class NightChatSource {
    ONLINE,
    OFFLINE,
    OFFLINE_BASIC
}

data class NightChatReply(
    val message: String,
    val source: NightChatSource
)

class NightChatCoordinator(context: Context) {

    private val appContext = context.applicationContext

    private val api = NightApi(appContext)
    private val offline = OfflineAssistant(appContext)

    private val modelManager =
        NightOfflineModelManager(appContext)

    private val offlineEngine =
        NightOfflineEngine(appContext)

    private val engineMutex = Mutex()

    private suspend fun prepareOfflineEngine(): Boolean {
        return engineMutex.withLock {
            if (offlineEngine.isReady()) {
                return@withLock true
            }

            val model = modelManager.listModels()
                .firstOrNull {
                    it.status == NightModelStatus.AVAILABLE
                }
                ?: return@withLock false

            val status = offlineEngine.initialize(model.name)

            status == NightOfflineEngineStatus.READY
        }
    }

    suspend fun sendMessage(message: String): NightChatReply {
        val input = message.trim()

        require(input.isNotBlank()) {
            "Message cannot be empty."
        }

        // 1. Try Online AI first.
        if (Config.isReady(appContext)) {
            try {
                val history = NightData.getLog(13)
                    .dropLast(1)
                    .takeLast(12)
                    .mapNotNull { (who, text) ->
                        when (who) {
                            "u" -> "user" to text
                            "n" -> "assistant" to text
                            else -> null
                        }
                    }

                val result = api.chat(input, history)

                if (result.reply.isNotBlank()) {
                    return NightChatReply(
                        message = result.reply,
                        source = NightChatSource.ONLINE
                    )
                }
            } catch (_: Exception) {
                // Continue to Offline AI.
            }
        }

        // 2. Try the installed Offline AI model.
        try {
            val ready = prepareOfflineEngine()

            if (ready) {
                val result = engineMutex.withLock {
                    offlineEngine.generateResponse(
                        prompt = input,
                        maxTokens = 512
                    )
                }

                if (result.success && result.response.isNotBlank()) {
                    return NightChatReply(
                        message = result.response,
                        source = NightChatSource.OFFLINE
                    )
                }
            }
        } catch (_: Exception) {
            // Continue to basic offline assistant.
        }

        // 3. Last fallback: basic offline assistant.
        return NightChatReply(
            message = offline.reply(input),
            source = NightChatSource.OFFLINE_BASIC
        )
    }

    suspend fun shutdown() {
        engineMutex.withLock {
            offlineEngine.shutdown()
        }
    }
}
