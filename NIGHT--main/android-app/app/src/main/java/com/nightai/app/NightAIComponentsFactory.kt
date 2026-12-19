package com.nightai.app

import android.content.Context

data class NightAIComponents(
    val offlineEngine: NightOfflineEngine,
    val hybridEngine: NightHybridEngine,
    val aiController: NightAIController,
    val voiceController: NightVoiceChatController
) {
    suspend fun shutdown() {
        voiceController.shutdown()
        offlineEngine.shutdown()
    }
}

object NightAIComponentsFactory {

    @Suppress("UNUSED_PARAMETER")
    suspend fun create(
        context: Context,
        modelFileName: String? = null,
        onUserText: (String) -> Unit = {},
        onAIResponse: (NightFormattedResponse) -> Unit = {},
        onVoiceError: (String) -> Unit = {}
    ): NightAIComponents {

        val appContext = context.applicationContext

        // Offline model initialization disabled.
        val offlineEngine = NightOfflineEngine(appContext)

        val serverUrl = Config.serverUrl(appContext)
            .trim()
            .trimEnd('/')
            .ifBlank {
                ServerPrefs.getUrl(appContext).trimEnd('/')
            }

        val onlineEngine = NightOnlineEngine(
            NightOnlineConfig(
                endpoint = "$serverUrl/api/chat",
                apiKey = Config.token(appContext),
                model = ""
            )
        )

        val networkManager = NightNetworkManager(appContext)

        val hybridEngine = NightHybridEngine(
            onlineEngine,
            offlineEngine,
            networkManager
        )

        hybridEngine.setMode(NightAIMode.ONLINE)

        val aiController = NightAIController(
            NightCommandRouter(),
            hybridEngine,
            NightResponseFormatter()
        )

        val voiceController = NightVoiceChatController(
            appContext,
            aiController,
            onUserText,
            onAIResponse,
            onVoiceError
        )

        return NightAIComponents(
            offlineEngine,
            hybridEngine,
            aiController,
            voiceController
        )
    }
}
