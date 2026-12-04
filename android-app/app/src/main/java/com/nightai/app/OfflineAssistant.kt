package com.nightai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OfflineAssistant(context: Context) {

    private val prefs = context.getSharedPreferences(
        "night_offline_memory",
        Context.MODE_PRIVATE
    )

    private val history = JSONArray()

    init {
        val saved = prefs.getString("chat_history", "[]") ?: "[]"
        try {
            val old = JSONArray(saved)
            for (i in 0 until old.length()) {
                history.put(old.getJSONObject(i))
            }
        } catch (_: Exception) {
            history.put(JSONObject())
        }
    }

    fun reply(message: String): String {
        val input = message.trim()
        if (input.isEmpty()) return "कृपया अपना सवाल लिखें।"

        val q = input.lowercase(Locale.ROOT)

        val answer = when {
            q.matches(Regex(".*\\b(hi|hello|hey)\\b.*")) ||
                q.contains("नमस्ते") ||
                q.contains("नमस्कार") ->
                "नमस्ते! मैं NIGHT हूँ। अभी Offline Mode में काम कर रहा हूँ। बताइए, क्या मदद चाहिए?"

            q.contains("who are you") ||
                q.contains("तुम कौन") ->
                "मैं NIGHT AI हूँ। मैं आपके डिवाइस पर उपलब्ध Offline सुविधाओं से आपकी मदद करता हूँ।"

            q.contains("time") ||
                q.contains("समय") ->
                "अभी समय है: " +
                    SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

            q.contains("date") ||
                q.contains("तारीख") ||
                q.contains("आज कौन सा दिन") ->
                "आज की तारीख: " +
                    SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())

            q.contains("offline") ||
                q.contains("इंटरनेट") ->
                "मैं अभी Offline Mode में हूँ। इस मोड में इंटरनेट की जरूरत नहीं है।"

            q.contains("thank") ||
                q.contains("धन्यवाद") ->
                "आपका स्वागत है! मैं मदद के लिए तैयार हूँ।"

            q.contains("help") ||
                q.contains("मदद") ->
                "मैं अभी सामान्य सवालों, समय, तारीख और बातचीत में मदद कर सकता हूँ।"

            q.contains("bye") ||
                q.contains("अलविदा") ->
                "ठीक है! जब भी जरूरत हो, NIGHT उपलब्ध है।"

            else ->
                "मैंने आपका सवाल समझने की कोशिश की, लेकिन मेरे Offline ज्ञान में इसका जवाब अभी उपलब्ध नहीं है। इंटरनेट कनेक्शन मिलने पर Online AI से जवाब लिया जा सकेगा।"
        }

        saveMessage("user", input)
        saveMessage("assistant", answer)

        return answer
    }

    private fun saveMessage(role: String, text: String) {
        history.put(
            JSONObject()
                .put("role", role)
                .put("text", text)
                .put("time", System.currentTimeMillis())
        )

        while (history.length() > 100) {
            history.remove(0)
        }

        prefs.edit()
            .putString("chat_history", history.toString())
            .apply()
    }

    fun getHistory(): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()

        for (i in 0 until history.length()) {
            val item = history.optJSONObject(i) ?: continue
            result.add(
                item.optString("role") to item.optString("text")
            )
        }

        return result
    }

    fun clearHistory() {
        while (history.length() > 0) {
            history.remove(0)
        }

        prefs.edit().remove("chat_history").apply()
    }
}
