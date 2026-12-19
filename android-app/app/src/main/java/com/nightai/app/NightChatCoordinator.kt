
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

    private val modelMutex = Mutex()

    @Volatile
    private var initializedModelName: String? = null

    suspend fun sendMessage(message: String): NightChatReply {

        val input = message.trim()

        require(input.isNotBlank()) {
            "Message cannot be empty."
        }

        // 1. Prepare conversation history.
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

        // 2. Try online AI first.
        if (Config.isReady(appContext)) {
            try {
                val result = api.chat(input, history)

                if (result.reply.isNotBlank()) {
                    return NightChatReply(
                        message = result.reply.trim(),
                        source = NightChatSource.ONLINE
                    )
                }
            } catch (_: Exception) {
                // Continue with local AI.
            }
        }

        // 3. Try the installed offline language model.
        val localAnswer = tryOfflineModel(
            input,
            history
        )

        if (!localAnswer.isNullOrBlank()) {
            return NightChatReply(
                message = localAnswer,
                source = NightChatSource.OFFLINE
            )
        }

        // 4. Use the existing offline assistant as fallback.
        return NightChatReply(
            message = offline.reply(input),
            source = NightChatSource.OFFLINE
        )
    }

    private suspend fun tryOfflineModel(
        input: String,
        history: List<Pair<String, String>>
    ): String? {

        return modelMutex.withLock {

            try {

                val model = modelManager.listModels()
                    .firstOrNull {
                        it.status == NightModelStatus.AVAILABLE
                    }
                    ?: return@withLock null

                // Initialize only when necessary.
                if (
                    !offlineEngine.isReady() ||
                    initializedModelName != model.name
                ) {

                    offlineEngine.shutdown()

                    val status = offlineEngine.initialize(
                        model.name
                    )

                    if (
                        status != NightOfflineEngineStatus.READY
                    ) {
                        initializedModelName = null
                        return@withLock null
                    }

                    initializedModelName = model.name
                }

                // Give the local model conversation context.
                val prompt = buildPrompt(
                    input,
                    history
                )

                val result = offlineEngine.generateResponse(
                    prompt = prompt,
                    maxTokens = 512
                )

                if (!result.success) {
                    return@withLock null
                }

                cleanResponse(result.response)

            } catch (_: Exception) {
                initializedModelName = null
                null
            }
        }
    }

    private fun buildPrompt(
        input: String,
        history: List<Pair<String, String>>
    ): String {

        val conversation = history
            .takeLast(10)
            .joinToString("\n") { (role, text) ->

                val speaker = if (role == "user") {
                    "User"
                } else {
                    "NIGHT"
                }

                "$speaker: $text"
            }

        return """
            You are NIGHT AI, a helpful conversational AI assistant.

            Rules:
            1. Understand the user's complete message.
            2. Reply naturally and clearly.
            3. Use the same language as the user.
            4. Prefer Hindi when the user speaks Hindi.
            5. Remember the context provided in this conversation.
            6. Answer the actual question instead of giving unrelated replies.
            7. Never invent facts or claim that you accessed information
               that is not available.
            8. Keep simple answers short.
            9. Explain complicated questions step by step.
            10. If information is uncertain, explain the uncertainty.

            Previous conversation:
            $conversation

            User: $input

            NIGHT:
        """.trimIndent()
    }

    private fun cleanResponse(raw: String): String? {

        val answer = raw.trim()
            .removePrefix("NIGHT:")
            .removePrefix("Assistant:")
            .trim()

        if (answer.isBlank()) return null

        if (
            answer.equals("NIGHT:", ignoreCase = true) ||
            answer.equals("Assistant:", ignoreCase = true)
        ) {
            return null
        }

        return answer
    }

    suspend fun shutdown() {
        modelMutex.withLock {
            offlineEngine.shutdown()
            initializedModelName = null
        }
    }
}
