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

    suspend fun sendMessage(
        message: String
    ): NightChatReply {

        val input = message.trim()

        require(input.isNotBlank()) {
            "Message cannot be empty."
        }

        check(Config.isReady(appContext)) {
            "Online AI की API settings उपलब्ध नहीं हैं।"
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

        try {
            val result = api.chat(input, history)
            val reply = result.reply.trim()

            check(reply.isNotBlank()) {
                "Online AI से खाली जवाब मिला।"
            }

            return NightChatReply(
                message = reply,
                source = NightChatSource.ONLINE
            )

        } catch (e: CancellationException) {
            throw e
        }
    }

    suspend fun shutdown() {
        // No offline model to shut down.
    }
}
