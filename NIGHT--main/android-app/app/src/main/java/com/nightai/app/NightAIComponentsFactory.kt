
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

    suspend fun create(
        context: Context,
        modelFileName: String? = null,
        onUserText: (String) -> Unit = {},
        onAIResponse: (NightFormattedResponse) -> Unit = {},
        onVoiceError: (String) -> Unit = {}
    ): NightAIComponents {

        val appContext = context.applicationContext

        val modelManager = NightOfflineModelManager(appContext)
        val offlineEngine = NightOfflineEngine(appContext)

        val selectedModel = modelFileName
            ?: modelManager.listModels()
                .firstOrNull {
                    it.status == NightModelStatus.AVAILABLE
                }?.name

        if (!selectedModel.isNullOrBlank()) {
            offlineEngine.initialize(selectedModel)
        }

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
