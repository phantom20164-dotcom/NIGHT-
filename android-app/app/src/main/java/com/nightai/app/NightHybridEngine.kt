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

    fun setMode(mode: NightAIMode) {
        // Online-only mode.
    }

    fun getMode(): NightAIMode = NightAIMode.ONLINE

    suspend fun generate(
        prompt: String,
        maxTokens: Int = 512
    ): NightHybridResult {

        if (prompt.isBlank()) {
            return failure("कृपया अपना सवाल लिखें।")
        }

        return try {
            val result = onlineEngine.sendPrompt(
                prompt.trim()
            )

            if (result.success &&
                result.response.isNotBlank()
            ) {
                NightHybridResult(
                    success = true,
                    response = result.response.trim(),
                    source = NightActiveSource.ONLINE
                )
            } else {
                failure(
                    result.error
                        ?: "Online AI से जवाब नहीं मिला।"
                )
            }

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failure(
                e.message
                    ?: "Online AI connection failed."
            )
        }
    }

    private fun failure(
        message: String
    ): NightHybridResult {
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
