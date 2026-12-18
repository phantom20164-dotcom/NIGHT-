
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
        hybridEngine.shutdown()
    }
}

object NightAIComponentsFactory {

    suspend fun create(
        context: Context,
        modelFileName: String? = null,
        onUserText: (String) -> Unit,
        onAIResponse: (NightFormattedResponse) -> Unit,
        onVoiceError: (String) -> Unit = {}
    ): NightAIComponents {

        val appContext = context.applicationContext

        val modelManager =
            NightOfflineModelManager(appContext)

        val offlineEngine =
            NightOfflineEngine(appContext)

        val availableModel = modelFileName
            ?: modelManager.listModels()
                .firstOrNull {
                    it.status == NightModelStatus.AVAILABLE
                }?.name

        if (!availableModel.isNullOrBlank()) {
            offlineEngine.initialize(availableModel)
        }

        val onlineEngine =
            NightOnlineEngine.fromContext(appContext)

        val networkManager =
            NightNetworkManager(appContext)

        val hybridEngine = NightHybridEngine(
            onlineEngine = onlineEngine,
            offlineEngine = offlineEngine,
            networkManager = networkManager
        )

        val aiController = NightAIController(
            commandRouter = NightCommandRouter(),
            hybridEngine = hybridEngine,
            responseFormatter = NightResponseFormatter()
        )

        val voiceController = NightVoiceChatController(
            context = appContext,
            aiController = aiController,
            onUserText = onUserText,
            onAIResponse = onAIResponse,
            onVoiceError = onVoiceError
        )

        return NightAIComponents(
            offlineEngine = offlineEngine,
            hybridEngine = hybridEngine,
            aiController = aiController,
            voiceController = voiceController
        )
    }
}
