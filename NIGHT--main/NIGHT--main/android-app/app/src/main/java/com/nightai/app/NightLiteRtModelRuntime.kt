package com.nightai.app

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NightLiteRtModelRuntime : NightLocalModelRuntime {

    private val mutex = Mutex()

    @Volatile
    private var engine: Engine? = null

    @Volatile
    private var conversation: Conversation? = null

    override suspend fun initialize(modelPath: String): Boolean =
        mutex.withLock {
            closeInternal()

            val modelFile = File(modelPath)

            if (!modelFile.isFile ||
                modelFile.length() <= 0L ||
                !modelFile.extension.equals("litertlm", true)
            ) {
                return@withLock false
            }

            var newEngine: Engine? = null
            var newConversation: Conversation? = null

            try {
                newEngine = Engine(
                    EngineConfig(
                        modelPath = modelFile.absolutePath,
                        backend = Backend.CPU()
                    )
                )

                newEngine.initialize()
                newConversation = newEngine.createConversation()

                engine = newEngine
                conversation = newConversation

                true
            } catch (_: Exception) {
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
    ): String = mutex.withLock {

        require(prompt.isNotBlank()) {
            "Prompt cannot be empty."
        }

        val activeEngine = engine
            ?: error("Offline Engine is not initialized.")

        check(activeEngine.isInitialized()) {
            "Offline Engine is not ready."
        }

        val activeConversation = conversation
            ?: error("Offline Conversation is not initialized.")

        val response = activeConversation.sendMessage(
            prompt.trim(),
            maxOutputToken = maxTokens.coerceIn(1, 2048)
        )

        response.text.trim()
    }

    override suspend fun close() {
        mutex.withLock {
            closeInternal()
        }
    }

    private fun closeInternal() {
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
        return engine?.isInitialized() == true &&
            conversation != null
    }
}
