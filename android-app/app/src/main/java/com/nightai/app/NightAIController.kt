package com.nightai.app

import kotlinx.coroutines.CancellationException

class NightAIController(
    private val commandRouter: NightCommandRouter,
    private val hybridEngine: NightHybridEngine,
    private val responseFormatter: NightResponseFormatter
) {

    suspend fun ask(
        userMessage: String,
        maxTokens: Int = 512
    ): NightFormattedResponse {

        if (userMessage.isBlank()) {
            return responseFormatter.formatError(
                "कृपया पहले अपना सवाल लिखें।"
            )
        }

        return try {

            val route = commandRouter.route(
                userMessage.trim()
            )

            val result = hybridEngine.generate(
                prompt = route.prompt,
                maxTokens = maxTokens
            )

            if (!result.success) {
                return responseFormatter.formatError(
                    result.error
                        ?: "अभी जवाब उपलब्ध नहीं है।"
                )
            }

            if (result.response.isBlank()) {
                return responseFormatter.formatError(
                    "AI से खाली जवाब मिला।"
                )
            }

            responseFormatter.format(
                message = result.response.trim(),
                type = NightResponseType.GENERAL,
                title = when (result.source) {

                    NightActiveSource.ONLINE ->
                        "NIGHT AI · Online"

                    NightActiveSource.OFFLINE ->
                        "NIGHT AI · Offline"

                    NightActiveSource.NONE ->
                        "NIGHT AI"
                }
            )

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            responseFormatter.formatError(
                e.message
                    ?: "एक अनजान समस्या हुई।"
            )
        }
    }

    fun setMode(mode: NightAIMode) {
        hybridEngine.setMode(mode)
    }

    fun getMode(): NightAIMode {
        return hybridEngine.getMode()
    }

    fun getOfflineStatus(): NightOfflineEngineStatus {
        return hybridEngine.getOfflineStatus()
    }
}
