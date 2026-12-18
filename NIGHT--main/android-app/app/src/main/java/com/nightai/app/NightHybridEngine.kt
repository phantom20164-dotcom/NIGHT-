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

    fun getMode(): NightAIMode = selectedMode

    suspend fun generate(
        prompt: String,
        maxTokens: Int = 512
    ): NightHybridResult {

        if (prompt.isBlank()) {
            return failure("कृपया अपना सवाल लिखें।")
        }

        val tokenLimit = maxTokens.coerceIn(1, 2048)

        return when (selectedMode) {
            NightAIMode.ONLINE ->
                onlineWithOfflineFallback(prompt, tokenLimit)

            NightAIMode.OFFLINE ->
                generateOffline(prompt, tokenLimit)

            NightAIMode.AUTO -> {
                if (hasInternet()) {
                    onlineWithOfflineFallback(prompt, tokenLimit)
                } else {
                    generateOffline(prompt, tokenLimit)
                }
            }
        }
    }

    private fun hasInternet(): Boolean {
        return try {
            networkManager.isInternetAvailable()
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun onlineWithOfflineFallback(
        prompt: String,
        maxTokens: Int
    ): NightHybridResult {

        if (hasInternet()) {
            try {
                val online = onlineEngine.sendPrompt(prompt)

                if (online.success && online.response.isNotBlank()) {
                    return NightHybridResult(
                        success = true,
                        response = online.response.trim(),
                        source = NightActiveSource.ONLINE
                    )
                }
            } catch (_: Exception) {
                // Online failed; continue with offline AI.
            }
        }

        return generateOffline(prompt, maxTokens)
    }

    private suspend fun generateOffline(
        prompt: String,
        maxTokens: Int
    ): NightHybridResult {

        return try {
            val offline = offlineEngine.generateResponse(
                prompt = prompt,
                maxTokens = maxTokens
            )

            if (offline.success && offline.response.isNotBlank()) {
                NightHybridResult(
                    success = true,
                    response = offline.response.trim(),
                    source = NightActiveSource.OFFLINE
                )
            } else {
                failure(
                    offline.error ?: "Offline AI अभी तैयार नहीं है।"
                )
            }
        } catch (exception: Exception) {
            failure(
                exception.message ?: "Offline AI में समस्या हुई।"
            )
        }
    }

    private fun failure(message: String): NightHybridResult {
        return NightHybridResult(
            success = false,
            response = "",
            source = NightActiveSource.NONE,
            error = message
        )
    }

    fun getOfflineStatus(): NightOfflineEngineStatus {
        return offlineEngine.getStatus()
    }
}
