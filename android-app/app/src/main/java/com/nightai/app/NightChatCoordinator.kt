package com.nightai.app

import android.content.Context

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
    private val onlineApi = NightApi(appContext)
    private val offlineAssistant = OfflineAssistant(appContext)

    suspend fun sendMessage(message: String): NightChatReply {

        val input = message.trim()

        require(input.isNotBlank()) {
            "Message cannot be empty."
        }

        if (Config.isReady(appContext)) {
            try {
                // Current user message is already saved in NightData.
                // Exclude it to avoid sending it twice.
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

                val result = onlineApi.chat(
                    message = input,
                    history = history
                )

                if (result.reply.isNotBlank()) {
                    return NightChatReply(
                        message = result.reply,
                        source = NightChatSource.ONLINE
                    )
                }
            } catch (_: Exception) {
                // Continue with offline fallback.
            }
        }

        val offlineReply = try {
            offlineAssistant.reply(input)
        } catch (_: Exception) {
            "माफ़ कीजिए, अभी जवाब तैयार नहीं हो पाया।"
        }

        return NightChatReply(
            message = offlineReply,
            source = NightChatSource.OFFLINE
        )
    }
}

