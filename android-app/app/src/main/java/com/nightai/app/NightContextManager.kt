
package com.nightai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class NightContextMessage(
    val role: String,
    val message: String,
    val timestamp: Long
)

class NightContextManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("night_context_manager", Context.MODE_PRIVATE)

    private val historyKey = "conversation_context"
    private val maxMessages = 100

    @Synchronized
    fun addMessage(role: String, message: String): Boolean {
        if (message.isBlank()) return false

        val normalizedRole = role.trim().lowercase()

        if (normalizedRole !in listOf("user", "assistant")) {
            return false
        }

        val history = getHistory().toMutableList()

        history.add(
            NightContextMessage(
                role = normalizedRole,
                message = message.trim(),
                timestamp = System.currentTimeMillis()
            )
        )

        val limitedHistory = history.takeLast(maxMessages)
        return saveHistory(limitedHistory)
    }

    @Synchronized
    fun getHistory(): List<NightContextMessage> {
        val raw = prefs.getString(historyKey, "[]") ?: "[]"

        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<NightContextMessage>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                result.add(
                    NightContextMessage(
                        role = item.optString("role"),
                        message = item.optString("message"),
                        timestamp = item.optLong("timestamp")
                    )
                )
            }

            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getRecentHistory(count: Int = 10): List<NightContextMessage> {
        return getHistory().takeLast(count.coerceAtLeast(0))
    }

    fun getLastUserMessage(): String? {
        return getHistory()
            .lastOrNull { it.role == "user" }
            ?.message
    }

    fun getLastAssistantMessage(): String? {
        return getHistory()
            .lastOrNull { it.role == "assistant" }
            ?.message
    }

    fun buildContextPrompt(count: Int = 10): String {
        val recent = getRecentHistory(count)

        if (recent.isEmpty()) {
            return "No previous conversation context is available."
        }

        return buildString {
            appendLine("Previous conversation:")
            recent.forEach { item ->
                val speaker = if (item.role == "user") "User" else "Assistant"
                appendLine("$speaker: ${item.message}")
            }
            appendLine("Use this context only when relevant.")
        }
    }

    @Synchronized
    fun clearHistory(): Boolean {
        return prefs.edit().remove(historyKey).commit()
    }

    fun getMessageCount(): Int = getHistory().size

    private fun saveHistory(
        history: List<NightContextMessage>
    ): Boolean {
        return try {
            val array = JSONArray()

            history.forEach { item ->
                array.put(
                    JSONObject().apply {
                        put("role", item.role)
                        put("message", item.message)
                        put("timestamp", item.timestamp)
                    }
                )
            }

            prefs.edit()
                .putString(historyKey, array.toString())
                .commit()
        } catch (_: Exception) {
            false
        }
    }
}
