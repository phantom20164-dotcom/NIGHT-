package com.nightai.app

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object NightLocalChat {

    private val mutex = Mutex()

    private var engine: NightOfflineEngine? = null

    private var activeModel: String? = null

    suspend fun reply(
        context: Context,
        message: String,
        history: List<Pair<String, String>>
    ): String? = mutex.withLock {

        withContext(Dispatchers.IO) {

            try {

                val appContext =
                    context.applicationContext

                val manager =
                    NightOfflineModelManager(appContext)

                val model = manager.listModels()
                    .filter {
                        it.status == NightModelStatus.AVAILABLE
                    }
                    .sortedBy { it.name }
                    .firstOrNull()
                    ?: return@withContext null

                if (
                    engine == null ||
                    activeModel != model.name ||
                    engine?.isReady() != true
                ) {

                    engine?.shutdown()

                    val newEngine =
                        NightOfflineEngine(appContext)

                    val status =
                        newEngine.initialize(model.name)

                    if (
                        status != NightOfflineEngineStatus.READY
                    ) {
                        engine = null
                        activeModel = null
                        return@withContext null
                    }

                    engine = newEngine
                    activeModel = model.name
                }

                val prompt = buildString {

                    appendLine(
                        "You are NIGHT AI, a helpful assistant."
                    )

                    appendLine(
                        "Respond naturally and clearly."
                    )

                    appendLine(
                        "Use the language of the user."
                    )

                    appendLine(
                        "If you do not know, say so honestly."
                    )

                    appendLine()

                    history.takeLast(8).forEach {
                        appendLine("${it.first}: ${it.second}")
                    }

                    appendLine("User: $message")
                    append("Assistant: ")
                }

                val result = engine?.generateResponse(
                    prompt = prompt,
                    maxTokens = 512
                )

                if (result?.success == true) {
                    result.response.trim()
                        .takeIf { it.isNotBlank() }
                } else {
                    null
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                null
            }
        }
    }
}
