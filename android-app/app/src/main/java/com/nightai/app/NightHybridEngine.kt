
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

    suspend fun generate(
        prompt: String,
        maxTokens: Int = 512
    ): NightHybridResult {

        if (prompt.isBlank()) {
            return NightHybridResult(
                success = false,
                response = "",
                source = NightActiveSource.NONE,
                error = "Prompt cannot be empty."
            )
        }

        return when (selectedMode) {
            NightAIMode.ONLINE -> tryOnlineThenOffline(prompt, maxTokens)

            NightAIMode.OFFLINE -> tryOffline(prompt, maxTokens)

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
        val result = onlineEngine.sendPrompt(prompt)

        return if (result.success) {
            NightHybridResult(
                success = true,
                response = result.response,
                source = NightActiveSource.ONLINE
            )
        } else {
            NightHybridResult(
                success = false,
                response = "",
                source = NightActiveSource.NONE,
                error = result.error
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
                success = true,
                response = result.response,
                source = NightActiveSource.OFFLINE
            )
        } else {
            NightHybridResult(
                success = false,
                response = "",
                source = NightActiveSource.NONE,
                error = result.error
                    ?: "Offline AI is not ready."
            )
        }
    }

    fun getOfflineStatus(): NightOfflineEngineStatus {
        return offlineEngine.getStatus()
    }
}
