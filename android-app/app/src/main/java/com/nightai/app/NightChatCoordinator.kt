
package com.nightai.app

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class NightChatSource {
    ONLINE,
    OFFLINE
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

    private val offlineMutex = Mutex()

    private var loadedModelName: String? = null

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
                        message = result.reply.trim(),
                        source = NightChatSource.ONLINE
                    )
                }

            } catch (_: Exception) {
                // Continue to Offline AI.
            }
        }

        // 2. Try the installed LiteRT Offline Model.
        val localAnswer = try {
            offlineMutex.withLock {

                val availableModels =
                    modelManager.listModels()
                        .filter {
                            it.status == NightModelStatus.AVAILABLE
                        }
                        .sortedByDescending {
                            it.sizeBytes
                        }

                val model = availableModels.firstOrNull()

                if (model == null) {
                    null
                } else {

                    if (
                        !offlineEngine.isReady() ||
                        loadedModelName != model.name
                    ) {
                        val status =
                            offlineEngine.initialize(model.name)

                        if (
                            status ==
                            NightOfflineEngineStatus.READY
                        ) {
                            loadedModelName = model.name
                        } else {
                            loadedModelName = null
                        }
                    }

                    if (offlineEngine.isReady()) {

                        val result =
                            offlineEngine.generateResponse(
                                prompt = input,
                                maxTokens = 512
                            )

                        if (result.success) {
                            result.response
                        } else {
                            null
                        }

                    } else {
                        null
                    }
                }
            }

        } catch (_: Exception) {
            null
        }

        if (!localAnswer.isNullOrBlank()) {
            return NightChatReply(
                message = localAnswer.trim(),
                source = NightChatSource.OFFLINE
            )
        }

        // 3. Last fallback: existing rule-based Offline Assistant.
        val fallbackAnswer = try {
            offline.reply(input)
        } catch (_: Exception) {
            "अभी जवाब नहीं मिल पाया। कृपया दोबारा कोशिश करें।"
        }

        return NightChatReply(
            message = fallbackAnswer,
            source = NightChatSource.OFFLINE
        )
    }

    suspend fun shutdown() {
        offlineMutex.withLock {
            try {
                offlineEngine.shutdown()
            } catch (_: Exception) {
            }

            loadedModelName = null
        }
    }
}
