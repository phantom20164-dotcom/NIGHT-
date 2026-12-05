package com.nightai.app

import android.content.Context
import android.net.Uri
import org.json.JSONObject

class NightMemoryController(context: Context) {

    private val appContext = context.applicationContext
    private val memoryStore = LocalMemoryStore(appContext)

    fun saveMemory(
        title: String,
        content: String,
        category: String = "general"
    ): Boolean {
        return memoryStore.remember(title, content, category)
    }

    fun findMemory(query: String): List<JSONObject> {
        return memoryStore.searchMemories(query)
    }

    fun getMemories(): List<JSONObject> {
        return memoryStore.getAllMemories()
    }

    fun memoryCount(): Int {
        return memoryStore.getMemoryCount()
    }

    fun createBackup(): Uri? {
        return NightMemoryBackup.createBackup(appContext)
    }

    fun restoreBackup(uri: Uri): Boolean {
        return NightMemoryBackup.restoreBackup(appContext, uri)
    }
}

