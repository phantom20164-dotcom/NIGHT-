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

    private val offlineAssistant =
        OfflineAssistant(appContext)

    suspend fun sendMessage(message: String): NightChatReply {

        val input = message.trim()

        if (input.isBlank()) {
            return NightChatReply(
                "कृपया पहले अपना संदेश लिखें।",
                NightChatSource.OFFLINE
            )
        }

        // ONLINE AI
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

                val result = onlineApi.chat(
                    message = input,
                    history = history
                )

                if (result.reply.isNotBlank()) {
                    return NightChatReply(
                        result.reply,
                        NightChatSource.ONLINE
                    )
                }

            } catch (_: Exception) {
                // Online unavailable: use offline AI.
            }
        }

        // OFFLINE FALLBACK
        val answer = try {
            offlineAssistant.reply(input)
        } catch (_: Exception) {
            "माफ़ कीजिए, अभी जवाब तैयार नहीं हो पाया।"
        }

        return NightChatReply(
            answer,
            NightChatSource.OFFLINE
        )
    }
}
