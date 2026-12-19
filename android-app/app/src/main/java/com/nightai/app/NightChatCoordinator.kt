package com.nightai.app

import android.content.Context
import kotlinx.coroutines.CancellationException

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

    suspend fun sendMessage(
        message: String
    ): NightChatReply {

        val input = message.trim()

        require(input.isNotBlank()) {
            "Message cannot be empty."
        }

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

        // 1. Try online AI first.
        if (Config.isReady(appContext)) {

            try {

                val result = api.chat(input, history)

                if (result.reply.isNotBlank()) {
                    return NightChatReply(
                        message = result.reply,
                        source = NightChatSource.ONLINE
                    )
                }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                // Continue with offline AI.
            }
        }

        // 2. Try the local AI model.
        val localAnswer = try {

            NightLocalChat.reply(
                context = appContext,
                message = input,
                history = history
            )

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {
            null
        }

        if (!localAnswer.isNullOrBlank()) {

            return NightChatReply(
                message = localAnswer,
                source = NightChatSource.OFFLINE
            )
        }

        // 3. Use the existing offline assistant
        // when no local model is available.
        val fallbackAnswer = offline.reply(input)

        return NightChatReply(
            message = fallbackAnswer,
            source = NightChatSource.OFFLINE
        )
    }
}
