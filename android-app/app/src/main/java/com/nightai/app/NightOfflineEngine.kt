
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
    private val runtime: NightLocalModelRuntime =
        NightLiteRtModelRuntime()
) {

    private val modelManager =
        NightOfflineModelManager(context.applicationContext)

    @Volatile
    private var engineStatus =
        NightOfflineEngineStatus.NOT_READY

    @Volatile
    private var initializedModelPath: String? = null

    suspend fun initialize(
        modelFileName: String
    ): NightOfflineEngineStatus {

        engineStatus = NightOfflineEngineStatus.INITIALIZING
        initializedModelPath = null

        return withContext(Dispatchers.IO) {
            try {
                val model =
                    modelManager.getModelInfo(modelFileName)

                if (
                    model == null ||
                    model.status != NightModelStatus.AVAILABLE ||
                    !model.filePath.endsWith(
                        ".litertlm",
                        ignoreCase = true
                    )
                ) {
                    engineStatus =
                        NightOfflineEngineStatus.MODEL_MISSING

                    return@withContext engineStatus
                }

                val initialized =
                    runtime.initialize(model.filePath)

                if (initialized) {
                    initializedModelPath = model.filePath
                    engineStatus = NightOfflineEngineStatus.READY
                } else {
                    engineStatus = NightOfflineEngineStatus.ERROR
                }

                engineStatus

            } catch (_: Exception) {
                initializedModelPath = null
                engineStatus = NightOfflineEngineStatus.ERROR
                engineStatus
            }
        }
    }

    suspend fun generateResponse(
        prompt: String,
        maxTokens: Int = 512
    ): NightOfflineResult {

        if (!isReady()) {
            return NightOfflineResult(
                false,
                "",
                "Offline AI engine is not ready."
            )
        }

        if (prompt.isBlank()) {
            return NightOfflineResult(
                false,
                "",
                "Prompt cannot be empty."
            )
        }

        return withContext(Dispatchers.IO) {
            try {
                val output = runtime.generate(
                    prompt.trim(),
                    maxTokens.coerceIn(1, 2048)
                )

                if (output.isBlank()) {
                    NightOfflineResult(
                        false,
                        "",
                        "The local model returned an empty response."
                    )
                } else {
                    NightOfflineResult(
                        true,
                        output.trim()
                    )
                }

            } catch (exception: Exception) {
                NightOfflineResult(
                    false,
                    "",
                    exception.message
                        ?: "Offline generation failed."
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

    fun getLoadedModelPath(): String? {
        return initializedModelPath
    }

    suspend fun shutdown() {
        withContext(Dispatchers.IO) {
            try {
                runtime.close()
            } catch (_: Exception) {
            } finally {
                initializedModelPath = null
                engineStatus =
                    NightOfflineEngineStatus.NOT_READY
            }
        }
    }
}
