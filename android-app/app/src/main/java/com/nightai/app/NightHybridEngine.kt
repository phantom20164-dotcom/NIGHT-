package com.nightai.app

import kotlinx.coroutines.CancellationException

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
    private var selectedMode = NightAIMode.ONLINE

    fun setMode(mode: NightAIMode) {
        selectedMode = NightAIMode.ONLINE
    }

    fun getMode(): NightAIMode = selectedMode

    suspend fun generate(
        prompt: String,
        maxTokens: Int = 512
    ): NightHybridResult {

        if (prompt.isBlank()) {
            return failure("कृपया अपना सवाल लिखें।")
        }

        val connected = try {
            networkManager.isInternetAvailable()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

        if (!connected) {
            return failure(
                "Internet connection नहीं है। " +
                "NIGHT AI के लिए internet चालू करें।"
            )
        }

        return try {
            val result = onlineEngine.sendPrompt(prompt)

            if (result.success && result.response.isNotBlank()) {
                NightHybridResult(
                    success = true,
                    response = result.response.trim(),
                    source = NightActiveSource.ONLINE
                )
            } else {
                failure(
                    result.error ?: "Online AI से जवाब नहीं मिला।"
                )
            }

        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failure(
                "Online server से connection नहीं हो पाया।"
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
