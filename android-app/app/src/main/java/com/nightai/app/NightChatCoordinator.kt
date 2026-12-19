package com.nightai.app

import android.content.Context
import kotlinx.coroutines.CancellationException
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

    suspend fun sendMessage(
        message: String
    ): NightChatReply {

        val input = message.trim()

        require(input.isNotBlank()) {
            "Message cannot be empty."
        }

        // Online AI first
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

            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Continue to existing offline fallback.
            }
        }

        // Local AI fallback
        val localAnswer = try {

            offlineMutex.withLock {

                val model = modelManager.listModels()
                    .filter {
                        it.status == NightModelStatus.AVAILABLE
                    }
                    .sortedByDescending {
                        it.sizeBytes
                    }
                    .firstOrNull()

                if (model == null) {
                    null
                } else {

                    if (
                        !offlineEngine.isReady() ||
                        loadedModelName != model.name
                    ) {

                        val status =
                            offlineEngine.initialize(model.name)

                        loadedModelName =
                            if (
                                status ==
                                NightOfflineEngineStatus.READY
                            ) {
                                model.name
                            } else {
                                null
                            }
                    }

                    if (
                        offlineEngine.isReady() &&
                        loadedModelName == model.name
                    ) {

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

        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        if (!localAnswer.isNullOrBlank()) {
            return NightChatReply(
                message = localAnswer.trim(),
                source = NightChatSource.OFFLINE
            )
        }

        // Existing basic offline assistant
        val fallbackAnswer = try {

            offline.reply(input)

        } catch (e: CancellationException) {
            throw e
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
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                loadedModelName = null
            }
        }
    }
}
