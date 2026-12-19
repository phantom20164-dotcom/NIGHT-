package com.nightai.app

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object NightModelChatBridge {

    private val mutex = Mutex()

    private var engine: NightOfflineEngine? = null

    suspend fun reply(
        context: Context,
        message: String
    ): String? = mutex.withLock {

        val appContext = context.applicationContext
        val manager = NightOfflineModelManager(appContext)

        val model = manager.listModels()
            .filter {
                it.status == NightModelStatus.AVAILABLE
            }
            .sortedBy { it.name }
            .firstOrNull()
            ?: return@withLock null

        try {
            val localEngine = engine
                ?: NightOfflineEngine(appContext).also {
                    engine = it
                }

            if (!localEngine.isReady() ||
                localEngine.getLoadedModelPath() != model.filePath
            ) {
                localEngine.shutdown()

                val status = localEngine.initialize(model.name)

                if (status != NightOfflineEngineStatus.READY) {
                    return@withLock null
                }
            }

            val result = localEngine.generateResponse(message)

            if (result.success && result.response.isNotBlank()) {
                result.response
            } else {
                null
            }

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    suspend fun close() {
        mutex.withLock {
            engine?.shutdown()
            engine = null
        }
    }
}
