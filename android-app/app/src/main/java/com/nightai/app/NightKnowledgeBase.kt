
package com.nightai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class NightKnowledgeItem(
    val id: String,
    val title: String,
    val content: String,
    val category: String,
    val source: String,
    val createdAt: Long
)

class NightKnowledgeBase(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("night_knowledge_base", Context.MODE_PRIVATE)

    private val storageKey = "knowledge_items"

    @Synchronized
    fun add(
        title: String,
        content: String,
        category: String = "General",
        source: String = "Manual"
    ): String? {

        if (title.isBlank() || content.isBlank()) return null

        val items = getAll().toMutableList()

        val item = NightKnowledgeItem(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            content = content.trim(),
            category = category.trim().ifBlank { "General" },
            source = source.trim(),
            createdAt = System.currentTimeMillis()
        )

        items.add(item)

        return if (save(items)) item.id else null
    }

    fun getAll(): List<NightKnowledgeItem> {
        val raw = prefs.getString(storageKey, "[]") ?: "[]"

        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<NightKnowledgeItem>()

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue

                result.add(
                    NightKnowledgeItem(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        content = obj.optString("content"),
                        category = obj.optString("category", "General"),
                        source = obj.optString("source", "Manual"),
                        createdAt = obj.optLong("createdAt")
                    )
                )
            }

            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun search(query: String, limit: Int = 10): List<NightKnowledgeItem> {
        if (query.isBlank() || limit <= 0) return emptyList()

        val words = query.lowercase()
            .split(Regex("\\s+"))
            .filter { it.length > 1 }
            .toSet()

        if (words.isEmpty()) return emptyList()

        return getAll()
            .map { item ->
                val searchable = (
                    item.title + " " +
                    item.content + " " +
                    item.category
                ).lowercase()

                val score = words.count { word ->
                    searchable.contains(word)
                }

                item to score
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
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

    private fun save(items: List<NightKnowledgeItem>): Boolean {
        return try {
            val array = JSONArray()

            items.forEach { item ->
                array.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("content", item.content)
                        put("category", item.category)
                        put("source", item.source)
                        put("createdAt", item.createdAt)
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
