
package com.nightai.app

import android.content.Context
import java.util.Locale

class OfflineMemoryStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "night_offline_memory",
        Context.MODE_PRIVATE
    )

    private val maxItems = 300

    private fun norm(value: String): String {
        return value.lowercase(Locale.ROOT)
            .trim()
            .replace(Regex("\\s+"), " ")
    }

    // Learn a new phrase
    @Synchronized
    fun learn(phrase: String, target: String) {
        if (phrase.isBlank() || target.isBlank()) return

        put("learn_" + norm(phrase), target.trim())
    }

    // Recall a learned phrase
    @Synchronized
    fun recall(phrase: String): String? {
        if (phrase.isBlank()) return null

        return get("learn_" + norm(phrase))
    }

    // Save personal information
    @Synchronized
    fun remember(key: String, value: String) {
        if (key.isBlank() || value.isBlank()) return

        put("fact_" + norm(key), value.trim())
    }

    // Retrieve personal information
    @Synchronized
    fun fact(key: String): String? {
        if (key.isBlank()) return null

        return get("fact_" + norm(key))
    }

    // Delete one learned phrase
    @Synchronized
    fun forgetLearned(phrase: String) {
        if (phrase.isBlank()) return

        prefs.edit()
            .remove("learn_" + norm(phrase))
            .apply()
    }

    // Delete one personal fact
    @Synchronized
    fun forgetFact(key: String) {
        if (key.isBlank()) return

        prefs.edit()
            .remove("fact_" + norm(key))
            .apply()
    }

    // Count saved records
    @Synchronized
    fun size(): Int {
        return prefs.all.keys.count {
            it.startsWith("learn_") || it.startsWith("fact_")
        }
    }

    // Clear all records from this memory store
    @Synchronized
    fun clearAll() {
        val editor = prefs.edit()

        prefs.all.keys.forEach { key ->
            if (key.startsWith("learn_") || key.startsWith("fact_")) {
                editor.remove(key)
            }
        }

        editor.apply()
    }

    private fun put(key: String, value: String) {
        val safeValue = value.trim()
        if (safeValue.isEmpty()) return

        prefs.edit()
            .putString(
                key,
                System.currentTimeMillis().toString() + "|" + safeValue
            )
            .apply()

        trim()
    }

    private fun get(key: String): String? {
        val raw = prefs.getString(key, null) ?: return null
        val index = raw.indexOf('|')

        val value = if (index >= 0) {
            raw.substring(index + 1)
        } else {
            raw
        }

        return value.takeIf { it.isNotBlank() }
    }

    // Keep the newest 300 records
    @Synchronized
    private fun trim() {
        val records = prefs.all.entries.filter {
            it.key.startsWith("learn_") || it.key.startsWith("fact_")
        }

        if (records.size <= maxItems) return

        val oldest = records.sortedBy { entry ->
            (entry.value as? String)
                ?.substringBefore('|')
                ?.toLongOrNull() ?: 0L
        }

        val editor = prefs.edit()

        oldest.take(records.size - maxItems).forEach {
            editor.remove(it.key)
        }

        editor.apply()
    }
}
