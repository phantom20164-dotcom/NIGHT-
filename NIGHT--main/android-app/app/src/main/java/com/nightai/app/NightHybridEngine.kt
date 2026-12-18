
package com.nightai.app

enum class NightAIMode {
    AUTO,
    ONLINE,
    OFFLINE
}

enum class NightActiveSource {
    ONLINE,
    OFFLINE,
    NONE
}

data class NightHybridResult(
    val success: Boolean,
    val response: String,
    val source: NightActiveSource,
    val error: String? = null
)

class NightHybridEngine(
    private val onlineEngine: NightOnlineEngine,
    private val offlineEngine: NightOfflineEngine,
    private val networkManager: NightNetworkManager
) {

    @Volatile
    private var selectedMode = NightAIMode.AUTO

    fun setMode(mode: NightAIMode) {
        selectedMode = mode
    }

    fun getMode(): NightAIMode {
        return selectedMode
    }

    // Initialize the offline model before using offline generation.
    suspend fun initializeOffline(
        modelFileName: String
    ): NightOfflineEngineStatus {
        return offlineEngine.initialize(modelFileName)
    }

    suspend fun generate(
        prompt: String,
        maxTokens: Int = 512
    ): NightHybridResult {

        if (prompt.isBlank()) {
            return NightHybridResult(
                false,
                "",
                NightActiveSource.NONE,
                "Prompt cannot be empty."
            )
        }

        return when (selectedMode) {
            NightAIMode.ONLINE ->
                tryOnlineThenOffline(prompt, maxTokens)

            NightAIMode.OFFLINE ->
                tryOffline(prompt, maxTokens)

            NightAIMode.AUTO -> {
                if (networkManager.isInternetAvailable()) {
                    val onlineResult = tryOnline(prompt)

                    if (onlineResult.success) {
                        onlineResult
                    } else {
                        tryOffline(prompt, maxTokens)
                    }
                } else {
                    tryOffline(prompt, maxTokens)
                }
            }
        }
    }

    private suspend fun tryOnlineThenOffline(
        prompt: String,
        maxTokens: Int
    ): NightHybridResult {
        if (networkManager.isInternetAvailable()) {
            val result = tryOnline(prompt)
            if (result.success) return result
        }

        return tryOffline(prompt, maxTokens)
    }

    private suspend fun tryOnline(
        prompt: String
    ): NightHybridResult {
        return try {
            val result = onlineEngine.sendPrompt(prompt)

            if (result.success) {
                NightHybridResult(
                    true,
                    result.response,
                    NightActiveSource.ONLINE
                )
            } else {
                NightHybridResult(
                    false,
                    "",
                    NightActiveSource.NONE,
                    result.error
                )
            }
        } catch (exception: Exception) {
            NightHybridResult(
                false,
                "",
                NightActiveSource.NONE,
                exception.message ?: "Online request failed."
            )
        }
    }

    private suspend fun tryOffline(
        prompt: String,
        maxTokens: Int
    ): NightHybridResult {
        val result = offlineEngine.generateResponse(
            prompt = prompt,
            maxTokens = maxTokens
        )

        return if (result.success) {
            NightHybridResult(
                true,
                result.response,
                NightActiveSource.OFFLINE
            )
        } else {
            NightHybridResult(
                false,
                "",
                NightActiveSource.NONE,
                result.error ?: "Offline AI is not ready."
            )
        }
    }

    fun getOfflineStatus(): NightOfflineEngineStatus {
        return offlineEngine.getStatus()
    }

    suspend fun shutdown() {
        offlineEngine.shutdown()
    }
}
