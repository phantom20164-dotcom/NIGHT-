
package com.nightai.app

import android.content.Context
import org.json.JSONObject

class NightMemoryController(context: Context) {

    private val memoryStore = LocalMemoryStore(context.applicationContext)

    // Assistant की महत्वपूर्ण बात सेव करना
    fun saveMemory(
        title: String,
        content: String,
        category: String = "general"
    ): Boolean {
        return memoryStore.remember(
            title = title,
            content = content,
            category = category
        )
    }

    // Assistant को पुरानी यादें खोजने देना
    fun findMemory(query: String): List<JSONObject> {
        return memoryStore.searchMemories(query)
    }

    // सभी यादें प्राप्त करना
    fun getMemories(): List<JSONObject> {
        return memoryStore.getAllMemories()
    }

    // कितनी यादें सेव हैं
    fun memoryCount(): Int {
        return memoryStore.getMemoryCount()
    }

    // Backup बनाना
    fun createBackup(): android.net.Uri? {
        return NightMemoryBackup.createBackup(
            getApplicationContext()
        )
    }

    private fun getApplicationContext(): Context {
        return appContext
    }

    private val appContext = context.applicationContext
}
