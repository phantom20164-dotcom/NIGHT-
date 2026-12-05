package com.nightai.app

import android.content.Context

/**
 * Offline yaaddaasht: jo seekha ya yaad rakha, wo phone mein hi save hota hai.
 * Storage kam rakhne ke liye sirf 300 baatein rakhta hai, sabse purani apne aap hat jaati hain.
 */
class OfflineMemoryStore(context: Context) {

    private val prefs = context.getSharedPreferences("night_offline_memory", Context.MODE_PRIVATE)
    private val maxItems = 300

    private fun norm(s: String): String =
        s.lowercase().trim().replace(Regex("\\s+"), " ")

    fun learn(phrase: String, target: String) {
        put("learn_" + norm(phrase), target.trim())
    }

    fun recall(phrase: String): String? = get("learn_" + norm(phrase))

    fun remember(key: String, value: String) {
        put("fact_" + norm(key), value.trim())
    }

    fun fact(key: String): String? = get("fact_" + norm(key))

    private fun put(key: String, value: String) {
        val editor = prefs.edit()
        editor.putString(key, System.currentTimeMillis().toString() + "|" + value)
        editor.apply()
        trim()
    }

    private fun get(key: String): String? {
        val raw = prefs.getString(key, null) ?: return null
        val idx = raw.indexOf('|')
        return if (idx >= 0) raw.substring(idx + 1) else raw
    }

    private fun trim() {
        val all = prefs.all
        if (all.size <= maxItems) return
        val sorted = all.entries.sortedBy {
            (it.value as? String)?.substringBefore('|')?.toLongOrNull() ?: 0L
        }
        val editor = prefs.edit()
        for (i in 0 until (all.size - maxItems)) {
            editor.remove(sorted[i].key)
        }
        editor.apply()
    }
}
