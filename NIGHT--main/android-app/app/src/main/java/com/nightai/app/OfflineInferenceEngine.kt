
package com.nightai.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class OfflineInferenceEngine(context: Context) {

    private val runtime = OfflineModelRuntime(context)

    private val busy = AtomicBoolean(false)

    @Volatile
    private var initialized = false

    suspend fun initialize(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            val result = runtime.initialize()

            initialized = result.isSuccess

            result
        }
    }

    suspend fun generate(
        prompt: String
    ): Result<String> {

        if (prompt.isBlank()) {
            return Result.failure(
                IllegalArgumentException(
                    "कृपया अपना सवाल लिखें।"
                )
            )
        }

        if (!initialized) {
            return Result.failure(
                IllegalStateException(
                    "Offline AI अभी Initialize नहीं हुआ है।"
                )
            )
        }

        if (!busy.compareAndSet(false, true)) {
            return Result.failure(
                IllegalStateException(
                    "पहला सवाल अभी Process हो रहा है। कृपया प्रतीक्षा करें।"
                )
            )
        }

        return try {
            withContext(Dispatchers.IO) {

                runtime.generateReply(
                    prompt.trim()
                )
            }
        } finally {
            busy.set(false)
        }
    }

    fun isReady(): Boolean {
        return initialized && runtime.isReady
    }

    fun isBusy(): Boolean {
        return busy.get()
    }

    fun status(): String {
        return when {
            isBusy() -> "Offline AI सवाल का जवाब तैयार कर रहा है"
            isReady() -> "Offline AI तैयार है"
            else -> runtime.modelStatus()
        }
    }

    suspend fun shutdown() {
        withContext(Dispatchers.IO) {
            runtime.closeModel()
            initialized = false
        }
    }
}
