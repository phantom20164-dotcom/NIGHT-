
package com.nightai.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class NightApiResult(
    val reply: String,
    val actions: List<String>
)

class NightApi(context: Context) {

    private val appContext = context.applicationContext

    suspend fun chat(
        message: String,
        history: List<Pair<String, String>> = emptyList()
    ): NightApiResult? = withContext(Dispatchers.IO) {

        if (message.isBlank()) return@withContext null

        val baseUrl = Config.serverUrl(appContext).trimEnd('/')
        val token = Config.token(appContext)

        if (!baseUrl.startsWith("https://") || token.isBlank()) {
            return@withContext null
        }

        var connection: HttpURLConnection? = null

        try {
            val body = JSONObject().apply {
                put("message", message.trim())

                put("history", JSONArray().apply {
                    history.takeLast(12).forEach { (role, content) ->
                        if (
                            (role == "user" || role == "assistant") &&
                            content.isNotBlank()
                        ) {
                            put(JSONObject().apply {
                                put("role", role)
                                put("content", content.take(2000))
                            })
                        }
                    }
                })
            }

            connection = URL("$baseUrl/api/chat")
                .openConnection() as HttpURLConnection

            connection.apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 55000
                doOutput = true

                setRequestProperty(
                    "Authorization",
                    "Bearer $token"
                )
                setRequestProperty(
                    "Content-Type",
                    "application/json; charset=utf-8"
                )
                setRequestProperty(
                    "Accept",
                    "application/json"
                )
            }

            connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }

            val status = connection.responseCode

            val responseText = (
                if (status in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
            )?.bufferedReader()?.use {
                it.readText()
            }.orEmpty()

            if (status !in 200..299 || responseText.isBlank()) {
                return@withContext null
            }

            val json = JSONObject(responseText)

            val reply = json.optString("reply", "").trim()

            if (reply.isBlank()) {
                return@withContext null
            }

            val actionsJson = json.optJSONArray("actions")
                ?: JSONArray()

            val actions = mutableListOf<String>()

            for (i in 0 until actionsJson.length()) {
                val action = actionsJson.optJSONObject(i)
                    ?: continue

                actions.add(
                    action.optString("name", "unknown")
                )
            }

            NightApiResult(
                reply = reply,
                actions = actions
            )

        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
