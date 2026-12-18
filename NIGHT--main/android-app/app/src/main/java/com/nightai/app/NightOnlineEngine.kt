
package com.nightai.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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

    companion object {
        fun fromContext(context: Context): NightOnlineEngine {
            val baseUrl = Config.serverUrl(context)
                .trim()
                .trimEnd('/')
                .ifBlank { ServerPrefs.DEFAULT_URL }

            return NightOnlineEngine(
                NightOnlineConfig(
                    endpoint = "$baseUrl/api/chat",
                    apiKey = Config.token(context)
                )
            )
        }
    }

    suspend fun sendPrompt(
        prompt: String,
        history: List<Pair<String, String>> = emptyList()
    ): NightOnlineResult = withContext(Dispatchers.IO) {

        if (prompt.isBlank()) {
            return@withContext NightOnlineResult(
                false, "", "Prompt cannot be empty."
            )
        }

        if (!config.endpoint.startsWith("https://")) {
            return@withContext NightOnlineResult(
                false, "", "Secure HTTPS server required."
            )
        }

        if (config.apiKey.isBlank()) {
            return@withContext NightOnlineResult(
                false, "", "Server token is missing."
            )
        }

        var connection: HttpURLConnection? = null

        try {
            connection = (URL(config.endpoint).openConnection()
                as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 90000
                doOutput = true

                setRequestProperty(
                    "Content-Type",
                    "application/json; charset=utf-8"
                )
                setRequestProperty("Accept", "application/json")
                setRequestProperty(
                    "Authorization",
                    "Bearer ${config.apiKey}"
                )
            }

            val messages = JSONArray()

            history.takeLast(12).forEach { (role, content) ->
                messages.put(
                    JSONObject()
                        .put("role", role)
                        .put("content", content)
                )
            }

            val body = JSONObject()
                .put("message", prompt.trim())
                .put("history", messages)

            connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }

            val status = connection.responseCode

            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val raw = stream?.bufferedReader()?.use {
                it.readText()
            }.orEmpty()

            val json = runCatching {
                JSONObject(raw)
            }.getOrNull()

            if (status !in 200..299) {
                return@withContext NightOnlineResult(
                    false,
                    "",
                    json?.optString("reply")
                        ?.takeIf { it.isNotBlank() }
                        ?: "Server error: HTTP $status"
                )
            }

            val answer = json?.optString("reply")
                .orEmpty()
                .trim()

            if (answer.isBlank()) {
                NightOnlineResult(
                    false, "", "Server returned an empty reply."
                )
            } else {
                NightOnlineResult(true, answer)
            }

        } catch (exception: Exception) {
            NightOnlineResult(
                false,
                "",
                exception.message ?: "Online request failed."
            )
        } finally {
            connection?.disconnect()
        }
    }
}
