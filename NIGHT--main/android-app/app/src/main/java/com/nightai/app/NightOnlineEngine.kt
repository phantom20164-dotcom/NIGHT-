
package com.nightai.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class NightOnlineResult(
    val success: Boolean,
    val response: String,
    val error: String? = null
)

data class NightOnlineConfig(
    val endpoint: String,
    val apiKey: String,
    val model: String = ""
)

class NightOnlineEngine(
    private val config: NightOnlineConfig
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    private val jsonType =
        "application/json; charset=utf-8".toMediaType()

    companion object {
        fun fromContext(context: Context): NightOnlineEngine {
            val baseUrl = Config.serverUrl(context)
                .trim()
                .trimEnd('/')
                .ifBlank { ServerPrefs.getUrl(context).trimEnd('/') }

            return NightOnlineEngine(
                NightOnlineConfig(
                    endpoint = "$baseUrl/api/chat",
                    apiKey = Config.token(context)
                )
            )
        }
    }

    suspend fun sendPrompt(
        prompt: String
    ): NightOnlineResult = withContext(Dispatchers.IO) {

        if (prompt.isBlank()) {
            return@withContext NightOnlineResult(
                false, "", "सवाल खाली है।"
            )
        }

        if (!config.endpoint.startsWith("https://")) {
            return@withContext NightOnlineResult(
                false, "", "सही HTTPS Server URL सेट करें।"
            )
        }

        if (config.apiKey.isBlank()) {
            return@withContext NightOnlineResult(
                false, "", "Server Token उपलब्ध नहीं है।"
            )
        }

        try {
            val body = JSONObject()
                .put("message", prompt.trim())
                .put("history", JSONArray())

            val request = Request.Builder()
                .url(config.endpoint)
                .header("Authorization", "Bearer ${config.apiKey}")
                .header("Accept", "application/json")
                .post(body.toString().toRequestBody(jsonType))
                .build()

            client.newCall(request).execute().use { response ->

                val raw = response.body?.string().orEmpty()

                val json = runCatching {
                    JSONObject(raw)
                }.getOrNull()

                if (!response.isSuccessful) {
                    return@withContext NightOnlineResult(
                        false,
                        "",
                        json?.optString("reply")
                            ?.takeIf { it.isNotBlank() }
                            ?: "Server Error: HTTP ${response.code}"
                    )
                }

                val reply = json?.optString("reply")
                    .orEmpty()
                    .trim()

                if (reply.isBlank()) {
                    NightOnlineResult(
                        false, "", "Server से खाली जवाब मिला।"
                    )
                } else {
                    NightOnlineResult(
                        true, reply
                    )
                }
            }

        } catch (exception: Exception) {
            NightOnlineResult(
                false,
                "",
                exception.message ?: "Online connection failed."
            )
        }
    }
}
