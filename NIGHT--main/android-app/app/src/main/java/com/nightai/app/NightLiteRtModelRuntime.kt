package com.nightai.app

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Conversation
import java.io.File

/**
 * NIGHT AI on-device LiteRT-LM runtime.
 * Runs the local model without requiring an internet connection.
 */
class NightLiteRtModelRuntime : NightLocalModelRuntime {

    @Volatile
    private var engine: Engine? = null

    @Volatile
    private var conversation: Conversation? = null

    override suspend fun initialize(modelPath: String): Boolean {
        close()

        val modelFile = File(modelPath)

        if (!modelFile.exists() ||
            !modelFile.isFile ||
            modelFile.length() <= 0L ||
            !modelFile.extension.equals("litertlm", ignoreCase = true)
        ) {
            return false
        }

        var newEngine: Engine? = null
        var newConversation: Conversation? = null

        return try {
            val config = EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = Backend.CPU()
            )

            newEngine = Engine(config)
            newEngine.initialize()

            newConversation = newEngine.createConversation()

            engine = newEngine
            conversation = newConversation

            true
        } catch (exception: Exception) {
            try {
                newConversation?.close()
            } catch (_: Exception) {
            }

            try {
                newEngine?.close()
            } catch (_: Exception) {
            }

            engine = null
            conversation = null

            false
        }
    }

    override suspend fun generate(
        prompt: String,
        maxTokens: Int
    ): String {
        require(prompt.isNotBlank()) {
            "Prompt cannot be empty."
        }

        val activeConversation = conversation
            ?: throw IllegalStateException(
                "Offline model is not initialized."
            )

        // LiteRT-LM's synchronous call runs on the IO dispatcher
        // through NightOfflineEngine.
        val response = activeConversation.sendMessage(prompt.trim())

        return response.text.trim()
    }

    override suspend fun close() {
        val oldConversation = conversation
        val oldEngine = engine

        conversation = null
        engine = null

        try {
            oldConversation?.close()
        } catch (_: Exception) {
        }

        try {
            oldEngine?.close()
        } catch (_: Exception) {
        }
    }

    fun isLoaded(): Boolean {
        return engine != null && conversation != null
    }
}

