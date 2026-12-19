package com.nightai.app

import kotlinx.coroutines.CancellationException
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
    val model: String
)

class NightOnlineEngine(
    private val config: NightOnlineConfig
) {

    suspend fun sendPrompt(
        prompt: String
    ): NightOnlineResult = withContext(Dispatchers.IO) {

        if (prompt.isBlank()) {
            return@withContext NightOnlineResult(
                false,
                "",
                "कृपया अपना सवाल लिखें।"
            )
        }

        if (!config.endpoint.startsWith("https://")) {
            return@withContext NightOnlineResult(
                false,
                "",
                "HTTPS server URL सेट करें।"
            )
        }

        var connection: HttpURLConnection? = null

        try {
            val url = URL(config.endpoint)

            connection = (
                url.openConnection() as HttpURLConnection
            ).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 60000
                doOutput = true
                instanceFollowRedirects = false

                setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                setRequestProperty(
                    "Accept",
                    "application/json"
                )

                if (config.apiKey.isNotBlank()) {
                    setRequestProperty(
                        "Authorization",
                        "Bearer ${config.apiKey}"
                    )
                }
            }

            val body = buildRequestBody(prompt)

            connection.outputStream.use { output ->
                output.write(body.toByteArray(Charsets.UTF_8))
            }

            val statusCode = connection.responseCode

            if (statusCode !in 200..299) {
                return@withContext NightOnlineResult(
                    false,
                    "",
                    "Server error: HTTP $statusCode"
                )
            }

            val responseText = connection.inputStream
                .bufferedReader()
                .use { it.readText() }

            val json = JSONObject(responseText)

            val answer = extractAnswer(json)

            if (answer.isBlank()) {
                NightOnlineResult(
                    false,
                    "",
                    "AI से खाली जवाब मिला।"
                )
            } else {
                NightOnlineResult(
                    true,
                    answer
                )
            }

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {
            NightOnlineResult(
                false,
                "",
                "Online AI connection failed: " +
                    (e.message ?: "Unknown error")
            )

        } finally {
            connection?.disconnect()
        }
    }

    private fun buildRequestBody(
        prompt: String
    ): String {

        val message = JSONObject()
            .put("role", "user")
            .put("content", prompt)

        val messages = JSONArray()
            .put(message)

        return JSONObject()
            .put("model", config.model)
            .put("messages", messages)
            .toString()
    }

    private fun extractAnswer(
        json: JSONObject
    ): String {

        val choices = json.optJSONArray("choices")

        val message = choices
            ?.optJSONObject(0)
            ?.optJSONObject("message")

        val content = message
            ?.optString("content")
            .orEmpty()

        if (content.isNotBlank()) {
            return content.trim()
        }

        val reply = json.optString("reply", "")

        if (reply.isNotBlank()) {
            return reply.trim()
        }

        return json.optString("response", "").trim()
    }
}
