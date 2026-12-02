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

data class PendingAction(
    val id: String,
    val name: String,
    val args: JSONObject,
    val where: String,
    val ticket: String = ""
)

data class ChatResult(
    val reply: String,
    val actions: List<PendingAction>
)

class NightApi(private val ctx: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    private val jsonType =
        "application/json; charset=utf-8".toMediaType()

    private fun request(path: String, body: JSONObject): Request =
        Request.Builder()
            .url(Config.serverUrl(ctx) + path)
            .header("Authorization", "Bearer " + Config.token(ctx))
            .post(body.toString().toRequestBody(jsonType))
            .build()

    suspend fun chat(
        message: String,
        history: List<Pair<String, String>>
    ): ChatResult = withContext(Dispatchers.IO) {

        val hist = JSONArray()

        history.takeLast(12).forEach { (role, text) ->
            hist.put(
                JSONObject()
                    .put("role", role)
                    .put("content", text)
            )
        }

        val body = JSONObject()
            .put("message", message)
            .put("history", hist)

        try {
            client.newCall(request("/api/chat", body))
                .execute().use { resp ->

                    val raw = resp.body?.string().orEmpty()
                    val o = runCatching {
                        JSONObject(raw)
                    }.getOrNull()

                    if (!resp.isSuccessful) {
                        val msg = o?.optString("reply")
                            .orEmpty()
                            .ifBlank {
                                "सर्वर त्रुटि (${resp.code})"
                            }
                        throw IOException(msg)
                    }

                    val acts = mutableListOf<PendingAction>()
                    val arr = o?.optJSONArray("actions")

                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val a = arr.getJSONObject(i)

                            acts.add(
                                PendingAction(
                                    a.optString("id"),
                                    a.optString("name"),
                                    a.optJSONObject("args") ?: JSONObject(),
                                    a.optString("where"),
                                    a.optString("ticket")
                                )
                            )
                        }
                    }

                    ChatResult(
                        o?.optString("reply")
                            .orEmpty()
                            .ifBlank { "ठीक है।" },
                        acts
                    )
                }
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("जवाब पढ़ने में दिक्कत आई।")
        }
    }

    suspend fun executeServerAction(
        a: PendingAction
    ): String = withContext(Dispatchers.IO) {

        if (a.ticket.isBlank()) {
            throw IOException(
                "पुष्टि टिकट नहीं मिला। कृपया फिर से अनुरोध करें।"
            )
        }

        val body = JSONObject().put("ticket", a.ticket)

        client.newCall(
            request("/api/actions/execute", body)
        ).execute().use { resp ->

            val o = runCatching {
                JSONObject(resp.body?.string().orEmpty())
            }.getOrNull()

            if (!resp.isSuccessful || o?.optBoolean("ok") != true) {
                throw IOException(
                    o?.optString("error")
                        .orEmpty()
                        .ifBlank {
                            "कार्रवाई नहीं हो पाई (${resp.code})"
                        }
                )
            }

            o.optString("summary", "हो गया।")
        }
    }
}
