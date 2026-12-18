
package com.nightai.app

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class OfflineModelRuntime(context: Context) {

    private val appContext = context.applicationContext
    private val mutex = Mutex()

    private var engine: Engine? = null
    private var conversation:
        com.google.ai.edge.litertlm.Conversation? = null

    private val modelFile = File(
        appContext.filesDir,
        "models/night-model.litertlm"
    )

    private val cacheDirectory = File(
        appContext.cacheDir,
        "litert-cache"
    )

    @Volatile
    var isReady: Boolean = false
        private set

    fun modelExists(): Boolean {
        return modelFile.exists() &&
            modelFile.isFile &&
            modelFile.length() > 0
    }

    fun modelPath(): String {
        return modelFile.absolutePath
    }

    suspend fun initialize(): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    if (isReady && engine != null) {
                        return@withLock Result.success(Unit)
                    }

                    if (!modelExists()) {
                        return@withLock Result.failure(
                            IllegalStateException(
                                "AI Model उपलब्ध नहीं है। " +
                                "पहले .litertlm Model फोन में रखें।"
                            )
                        )
                    }

                    cacheDirectory.mkdirs()

                    val config = EngineConfig(
                        modelPath = modelFile.absolutePath,
                        backend = Backend.CPU(),
                        cacheDir = cacheDirectory.absolutePath
                    )

                    val newEngine = Engine(config)

                    try {
                        newEngine.initialize()

                        val newConversation =
                            newEngine.createConversation()

                        engine = newEngine
                        conversation = newConversation
                        isReady = true

                        Result.success(Unit)

                    } catch (error: Exception) {
                        newEngine.close()
                        throw error
                    }

                } catch (error: Exception) {
                    isReady = false
                    engine = null
                    conversation = null

                    Result.failure(error)
                }
            }
        }

    suspend fun generateReply(
        message: String
    ): Result<String> = withContext(Dispatchers.IO) {

        mutex.withLock {
            try {
                if (!isReady || conversation == null) {
                    return@withLock Result.failure(
                        IllegalStateException(
                            "Offline AI अभी तैयार नहीं है।"
                        )
                    )
                }

                if (message.isBlank()) {
                    return@withLock Result.failure(
                        IllegalArgumentException(
                            "Message खाली नहीं हो सकता।"
                        )
                    )
                }

                val response = conversation!!.sendMessage(
                    message.trim()
                )

                val answer = response.toString().trim()

                if (answer.isBlank()) {
                    Result.failure(
                        IllegalStateException(
                            "AI ने कोई जवाब नहीं दिया।"
                        )
                    )
                } else {
                    Result.success(answer)
                }

            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }

    suspend fun closeModel() =
        withContext(Dispatchers.IO) {

            mutex.withLock {
                try {
                    conversation?.close()
                } catch (_: Exception) {
                }

                try {
                    engine?.close()
                } catch (_: Exception) {
                }

                conversation = null
                engine = null
                isReady = false
            }
        }

    fun modelStatus(): String {
        return when {
            isReady -> "Offline AI तैयार है"
            !modelExists() -> "AI Model डाउनलोड होना बाकी है"
            else -> "AI Model अभी Load नहीं हुआ है"
        }
    }
}
