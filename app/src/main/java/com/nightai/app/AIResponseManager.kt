package com.nightai.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class AIResponseManager(
    context: Context,
    private val serverUrl: String
) {
    private val offline = OfflineCommandEngine(context)
    private val connection = ConnectionMonitor(context)

    suspend fun ask(question: String): String {
        if (question.isBlank()) {
            return "कृपया कुछ बोलें।"
        }

        if (!connection.isOnline()) {
            return offline.execute(question)
        }

        return withContext(Dispatchers.IO) {
            try {
                val url = URL(
                    "${serverUrl.trimEnd('/')}/api/chat"
                )

                val conn = url.openConnection()
                    as HttpURLConnection

                conn.requestMethod = "POST"
                conn.connectTimeout = 10000
                conn.readTimeout = 20000
                conn.doOutput = true
                conn.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                val safeQuestion = question
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")

                val body =
                    """{"message":"$safeQuestion"}"""

                conn.outputStream.use {
                    it.write(body.toByteArray(Charsets.UTF_8))
                }

                val responseCode = conn.responseCode

                if (responseCode !in 200..299) {
                    conn.disconnect()
                    return@withContext offline.execute(question)
                }

                val response = conn.inputStream
                    .bufferedReader()
                    .use { it.readText() }

                conn.disconnect()

                response
            } catch (e: Exception) {
                offline.execute(question)
            }
        }
    }
}
