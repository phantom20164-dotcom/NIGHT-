
package com.nightai.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class NightOfflineEngineStatus {
    NOT_READY,
    MODEL_MISSING,
    INITIALIZING,
    READY,
    ERROR
}

data class NightOfflineResult(
    val success: Boolean,
    val response: String,
    val error: String? = null
)

/**
 * Runtime adapter for a real on-device AI model.
 *
 * Connect a compatible inference runtime implementation
 * before expecting actual AI-generated responses.
 */
interface NightLocalModelRuntime {

    suspend fun initialize(modelPath: String): Boolean

    suspend fun generate(
        prompt: String,
        maxTokens: Int
    ): String

    suspend fun close()
}

class NightOfflineEngine(
    context: Context,
    private val runtime: NightLocalModelRuntime? = null
) {

    private val modelManager =
        NightOfflineModelManager(context.applicationContext)

    @Volatile
    private var engineStatus =
        NightOfflineEngineStatus.NOT_READY

    @Volatile
    private var initializedModelPath: String? = null

    suspend fun initialize(modelFileName: String): NightOfflineEngineStatus {
        engineStatus = NightOfflineEngineStatus.INITIALIZING

        return withContext(Dispatchers.IO) {
            try {
                val model = modelManager.getModelInfo(modelFileName)

                if (model == null ||
                    model.status != NightModelStatus.AVAILABLE
                ) {
                    engineStatus = NightOfflineEngineStatus.MODEL_MISSING
                    return@withContext engineStatus
                }

                val activeRuntime = runtime

                if (activeRuntime == null) {
                    engineStatus = NightOfflineEngineStatus.NOT_READY
                    return@withContext engineStatus
                }

                val initialized =
                    activeRuntime.initialize(model.filePath)

                if (initialized) {
                    initializedModelPath = model.filePath
                    engineStatus = NightOfflineEngineStatus.READY
                } else {
                    engineStatus = NightOfflineEngineStatus.ERROR
                }

                engineStatus
            } catch (_: Exception) {
                engineStatus = NightOfflineEngineStatus.ERROR
                engineStatus
            }
        }
    }

    suspend fun generateResponse(
        prompt: String,
        maxTokens: Int = 512
    ): NightOfflineResult {
        if (engineStatus != NightOfflineEngineStatus.READY) {
            return NightOfflineResult(
                success = false,
                response = "",
                error = "Offline AI engine is not ready."
            )
        }

        if (prompt.isBlank()) {
            return NightOfflineResult(
                success = false,
                response = "",
                error = "Prompt cannot be empty."
            )
        }

        return withContext(Dispatchers.IO) {
            try {
                val activeRuntime = runtime
                    ?: return@withContext NightOfflineResult(
                        false,
                        "",
                        "No local model runtime is connected."
                    )

                val output = activeRuntime.generate(
                    prompt = prompt.trim(),
                    maxTokens = maxTokens.coerceIn(1, 2048)
                )

                if (output.isBlank()) {
                    NightOfflineResult(
                        success = false,
                        response = "",
                        error = "The local model returned an empty response."
                    )
                } else {
                    NightOfflineResult(
                        success = true,
                        response = output.trim()
                    )
                }
            } catch (exception: Exception) {
                NightOfflineResult(
                    success = false,
                    response = "",
                    error = exception.message ?: "Offline generation failed."
                )
            }
        }
    }

    fun getStatus(): NightOfflineEngineStatus {
        return engineStatus
    }

    fun isReady(): Boolean {
        return engineStatus == NightOfflineEngineStatus.READY
    }

    suspend fun shutdown() {
        withContext(Dispatchers.IO) {
            try {
                runtime?.close()
            } catch (_: Exception) {
                // Ignore shutdown errors.
            } finally {
                initializedModelPath = null
                engineStatus = NightOfflineEngineStatus.NOT_READY
            }
        }
    }
}
