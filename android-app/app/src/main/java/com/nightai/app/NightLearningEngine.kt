
package com.nightai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class NightLearnedItem(
    val id: String,
    val question: String,
    val answer: String,
    val category: String,
    val createdAt: Long,
    val updatedAt: Long
)

class NightLearningEngine(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("night_learning_engine", Context.MODE_PRIVATE)

    private val storageKey = "learned_items"

    @Synchronized
    fun learn(
        question: String,
        answer: String,
        category: String = "General"
    ): Boolean {

        if (question.isBlank() || answer.isBlank()) {
            return false
        }

        val items = getAll().toMutableList()
        val normalized = question.trim().lowercase()

        val existingIndex = items.indexOfFirst {
            it.question.trim().lowercase() == normalized
        }

        val now = System.currentTimeMillis()

        if (existingIndex >= 0) {
            val old = items[existingIndex]

            items[existingIndex] = old.copy(
                answer = answer.trim(),
                category = category.trim().ifBlank { "General" },
                updatedAt = now
            )
        } else {
            items.add(
                NightLearnedItem(
                    id = java.util.UUID.randomUUID().toString(),
                    question = question.trim(),
                    answer = answer.trim(),
                    category = category.trim().ifBlank { "General" },
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        return save(items)
    }

    fun recall(question: String): NightLearnedItem? {
        if (question.isBlank()) return null

        val normalized = question.trim().lowercase()

        return getAll().firstOrNull {
            it.question.trim().lowercase() == normalized
        }
    }

    fun search(keyword: String): List<NightLearnedItem> {
        if (keyword.isBlank()) return emptyList()

        val query = keyword.trim().lowercase()

        return getAll().filter {
            it.question.lowercase().contains(query) ||
            it.answer.lowercase().contains(query) ||
            it.category.lowercase().contains(query)
        }
    }

    fun getAll(): List<NightLearnedItem> {
        val raw = prefs.getString(storageKey, "[]") ?: "[]"

        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<NightLearnedItem>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                result.add(
                    NightLearnedItem(
                        id = item.optString("id"),
                        question = item.optString("question"),
                        answer = item.optString("answer"),
                        category = item.optString("category", "General"),
                        createdAt = item.optLong("createdAt"),
                        updatedAt = item.optLong("updatedAt")
                    )
                )
            }

            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun delete(id: String): Boolean {
        val items = getAll()
        val updated = items.filterNot { it.id == id }

        if (updated.size == items.size) return false

        return save(updated)
    }

    @Synchronized
    fun clearAll(): Boolean {
        return prefs.edit().remove(storageKey).commit()
    }

    fun getCount(): Int = getAll().size

    private fun save(items: List<NightLearnedItem>): Boolean {
        return try {
            val array = JSONArray()

            items.forEach { item ->
                array.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("question", item.question)
                        put("answer", item.answer)
                        put("category", item.category)
                        put("createdAt", item.createdAt)
                        put("updatedAt", item.updatedAt)
                    }
                )
            }

            prefs.edit()
                .putString(storageKey, array.toString())
                .commit()
        } catch (_: Exception) {
            false
        }
    }
}
