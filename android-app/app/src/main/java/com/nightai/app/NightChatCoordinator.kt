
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

/**
 * Central coordinator for NIGHT AI text chat.
 * Keeps online and offline chat logic outside MainActivity.
 */
class NightChatCoordinator(context: Context) {

    private val appContext = context.applicationContext

    private val onlineApi = NightApi(appContext)

    private val offlineAssistant =
        OfflineAssistant(appContext)

    suspend fun sendMessage(message: String): NightChatReply {

        val input = message.trim()

        require(input.isNotBlank()) {
            "Message cannot be empty."
        }

        // Try online AI first when server settings are available.
        if (Config.isReady(appContext)) {

            try {
                val history = NightData.getLog(12)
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
                // Online failed. Continue with offline fallback.
            }
        }

        // Offline fallback.
        val offlineReply = try {
            offlineAssistant.reply(input)
        } catch (_: Exception) {
            "माफ़ कीजिए, अभी Online और Offline दोनों से जवाब नहीं मिल पाया।"
        }

        return NightChatReply(
            message = offlineReply,
            source = NightChatSource.OFFLINE
        )
    }
}
