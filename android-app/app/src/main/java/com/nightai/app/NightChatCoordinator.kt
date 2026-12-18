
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
    private val api = NightApi(appContext)
    private val offline = OfflineAssistant(appContext)

    suspend fun sendMessage(message: String): NightChatReply {
        val input = message.trim()

        require(input.isNotBlank()) {
            "Message cannot be empty."
        }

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
                        result.reply,
                        NightChatSource.ONLINE
                    )
                }
            } catch (_: Exception) {
                // Online failure: continue offline.
            }
        }

        val answer = offline.reply(input)

        return NightChatReply(
            answer,
            NightChatSource.OFFLINE
        )
    }
}
