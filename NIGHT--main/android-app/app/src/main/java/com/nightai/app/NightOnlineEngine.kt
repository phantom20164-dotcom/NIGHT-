
package com.nightai.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
                false, "", "Prompt cannot be empty."
            )
        }

        if (!config.endpoint.startsWith("https://")) {
            return@withContext NightOnlineResult(
                false, "", "A secure HTTPS endpoint is required."
            )
        }

        if (config.model.isBlank()) {
            return@withContext NightOnlineResult(
                false, "", "AI model name is missing."
            )
        }

        var connection: HttpURLConnection? = null

        try {
            connection = (URL(config.endpoint).openConnection()
                as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 30000
                doOutput = true

                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")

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

            val stream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseText = stream?.bufferedReader()?.use {
                it.readText()
            }.orEmpty()

            if (statusCode !in 200..299) {
                return@withContext NightOnlineResult(
                    false,
                    "",
                    "Online service returned HTTP $statusCode."
                )
            }

            val answer = extractAnswer(responseText)

            if (answer.isBlank()) {
                NightOnlineResult(
                    false,
                    "",
                    "Online service returned an empty answer."
                )
            } else {
                NightOnlineResult(
                    true,
                    answer
                )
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

    private fun buildRequestBody(prompt: String): String {
        val json = JSONObject()

        json.put("model", config.model)

        val message = JSONObject()
        message.put("role", "user")
        message.put("content", prompt)

        val messages = org.json.JSONArray()
        messages.put(message)

        json.put("messages", messages)

        return json.toString()
    }

    private fun extractAnswer(responseText: String): String {
        if (responseText.isBlank()) return ""

        return try {
            val root = JSONObject(responseText)

            val choices = root.optJSONArray("choices")
                ?: return root.optString("response", "").trim()

            if (choices.length() == 0) return ""

            val firstChoice = choices.optJSONObject(0)
                ?: return ""

            val message = firstChoice.optJSONObject("message")
                ?: return firstChoice.optString("text", "").trim()

            message.optString("content", "").trim()

        } catch (_: Exception) {
            ""
        }
    }
}
