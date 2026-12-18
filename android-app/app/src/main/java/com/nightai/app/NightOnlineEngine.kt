
package com.nightai.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
                "Prompt cannot be empty."
            )
        }

        if (!config.endpoint.startsWith("https://")) {
            return@withContext NightOnlineResult(
                false,
                "",
                "A secure HTTPS endpoint is required."
            )
        }

        var connection: HttpURLConnection? = null

        try {
            val url = URL(config.endpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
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
                NightOnlineResult(
                    success = false,
                    response = "",
                    error = "Online service returned HTTP $statusCode."
                )
            } else {
                NightOnlineResult(
                    success = true,
                    response = responseText
                )
            }

        } catch (exception: Exception) {
            NightOnlineResult(
                success = false,
                response = "",
                error = exception.message ?: "Online request failed."
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun buildRequestBody(prompt: String): String {
        return """
            {
              "model": "${escapeJson(config.model)}",
              "messages": [
                {
                  "role": "user",
                  "content": "${escapeJson(prompt)}"
                }
              ]
            }
        """.trimIndent()
    }

    private fun escapeJson(value: String): String {
        return buildString {
            value.forEach { char ->
                when (char) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> {
                        if (char.code < 0x20) {
                            append("\\u%04x".format(char.code))
                        } else {
                            append(char)
                        }
                    }
                }
            }
        }
    }
}
