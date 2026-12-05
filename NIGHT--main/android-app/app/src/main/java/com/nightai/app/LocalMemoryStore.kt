
package com.nightai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LocalMemoryStore(context: Context) {

    private val prefs = context.getSharedPreferences(
        "night_ai_saved_memories",
        Context.MODE_PRIVATE
    )

    private val memoryKey = "saved_memories"

    private fun loadMemories(): JSONArray {
        val saved = prefs.getString(memoryKey, "[]") ?: "[]"

        return try {
            JSONArray(saved)
        } catch (_: Exception) {
            JSONArray()
        }
    }

    private fun saveMemories(data: JSONArray) {
        prefs.edit()
            .putString(memoryKey, data.toString())
            .apply()
    }

    // नई याद सेव करना
    fun remember(
        title: String,
        content: String,
        category: String = "general"
    ): Boolean {

        val cleanTitle = title.trim()
        val cleanContent = content.trim()

        if (cleanTitle.isEmpty() || cleanContent.isEmpty()) {
            return false
        }

        val memories = loadMemories()

        // समान title वाली पुरानी याद को अपडेट करें
        for (i in 0 until memories.length()) {
            val item = memories.optJSONObject(i) ?: continue

            if (item.optString("title")
                    .equals(cleanTitle, ignoreCase = true)
            ) {
                item.put("content", cleanContent)
                item.put("category", category)
                item.put("updatedAt", System.currentTimeMillis())

                saveMemories(memories)
                return true
            }
        }

        val memory = JSONObject()
            .put("title", cleanTitle)
            .put("content", cleanContent)
            .put("category", category)
            .put("createdAt", System.currentTimeMillis())
            .put("updatedAt", System.currentTimeMillis())

        memories.put(memory)
        saveMemories(memories)

        return true
    }

    // सभी यादें प्राप्त करना
    fun getAllMemories(): List<JSONObject> {
        val memories = loadMemories()
        val result = mutableListOf<JSONObject>()

        for (i in 0 until memories.length()) {
            val item = memories.optJSONObject(i) ?: continue
            result.add(JSONObject(item.toString()))
        }

        return result
    }

    // किसी शब्द से यादें खोजना
    fun searchMemories(query: String): List<JSONObject> {
        val searchText = query.trim()

        if (searchText.isEmpty()) {
            return emptyList()
        }

        return getAllMemories().filter { item ->
            item.optString("title").contains(
                searchText,
                ignoreCase = true
            ) ||
            item.optString("content").contains(
                searchText,
                ignoreCase = true
            ) ||
            item.optString("category").contains(
                searchText,
                ignoreCase = true
            )
        }
    }

    // Title से एक याद हटाना
    fun deleteMemory(title: String): Boolean {
        val memories = loadMemories()
        val updated = JSONArray()
        var deleted = false

        for (i in 0 until memories.length()) {
            val item = memories.optJSONObject(i) ?: continue

            if (item.optString("title")
                    .equals(title.trim(), ignoreCase = true)
            ) {
                deleted = true
            } else {
                updated.put(item)
            }
        }

        if (deleted) {
            saveMemories(updated)
        }

        return deleted
    }

    // Backup के लिए JSON बनाना
    fun exportJson(): String {
        val backup = JSONObject()
            .put("app", "NIGHT AI")
            .put("backupType", "local_memories")
            .put("version", 1)
            .put("exportedAt", System.currentTimeMillis())
            .put("memories", loadMemories())

        return backup.toString(2)
    }

    // JSON Backup वापस लाना
    fun importJson(jsonText: String): Boolean {
        return try {
            val backup = JSONObject(jsonText)

            if (backup.optString("app") != "NIGHT AI") {
                return false
            }

            val imported = backup.optJSONArray("memories")
                ?: return false

            val current = loadMemories()

            for (i in 0 until imported.length()) {
                val item = imported.optJSONObject(i) ?: continue

                val title = item.optString("title").trim()
                val content = item.optString("content").trim()

                if (title.isEmpty() || content.isEmpty()) {
                    continue
                }

                remember(
                    title = title,
                    content = content,
                    category = item.optString(
                        "category",
                        "general"
                    )
                )
            }

            true
        } catch (_: Exception) {
            false
        }
    }

    // सभी यादें मिटाना
    fun clearAllMemories() {
        prefs.edit()
            .remove(memoryKey)
            .apply()
    }

    // कुल यादों की संख्या
    fun getMemoryCount(): Int {
        return loadMemories().length()
    }
}
