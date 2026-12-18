
package com.nightai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class NightTask(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val createdAt: Long,
    val completed: Boolean
)

class OfflineTaskManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("night_task_manager", Context.MODE_PRIVATE)

    private val key = "tasks"

    @Synchronized
    fun addTask(
        title: String,
        description: String = "",
        category: String = "General"
    ): NightTask? {
        if (title.isBlank()) return null

        val task = NightTask(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            description = description.trim(),
            category = category.trim().ifBlank { "General" },
            createdAt = System.currentTimeMillis(),
            completed = false
        )

        val tasks = getTasks().toMutableList()
        tasks.add(task)

        return if (saveTasks(tasks)) task else null
    }

    @Synchronized
    fun getTasks(): List<NightTask> {
        val raw = prefs.getString(key, "[]") ?: "[]"

        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<NightTask>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                result.add(
                    NightTask(
                        id = item.optString("id"),
                        title = item.optString("title"),
                        description = item.optString("description"),
                        category = item.optString("category", "General"),
                        createdAt = item.optLong("createdAt"),
                        completed = item.optBoolean("completed")
                    )
                )
            }

            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun completeTask(id: String): Boolean {
        val tasks = getTasks().toMutableList()
        val index = tasks.indexOfFirst { it.id == id }

        if (index == -1) return false

        tasks[index] = tasks[index].copy(completed = true)
        return saveTasks(tasks)
    }

    @Synchronized
    fun reopenTask(id: String): Boolean {
        val tasks = getTasks().toMutableList()
        val index = tasks.indexOfFirst { it.id == id }

        if (index == -1) return false

        tasks[index] = tasks[index].copy(completed = false)
        return saveTasks(tasks)
    }

    @Synchronized
    fun deleteTask(id: String): Boolean {
        val tasks = getTasks().filterNot { it.id == id }

        if (tasks.size == getTasks().size) return false

        return saveTasks(tasks)
    }

    @Synchronized
    fun clearCompleted(): Boolean {
        return saveTasks(getTasks().filterNot { it.completed })
    }

    fun getPendingTasks(): List<NightTask> {
        return getTasks().filterNot { it.completed }
    }

    fun getCompletedTasks(): List<NightTask> {
        return getTasks().filter { it.completed }
    }

    fun getTaskCount(): Int = getTasks().size

    private fun saveTasks(tasks: List<NightTask>): Boolean {
        return try {
            val array = JSONArray()

            tasks.forEach { task ->
                val item = JSONObject().apply {
                    put("id", task.id)
                    put("title", task.title)
                    put("description", task.description)
                    put("category", task.category)
                    put("createdAt", task.createdAt)
                    put("completed", task.completed)
                }

                array.put(item)
            }

            prefs.edit()
                .putString(key, array.toString())
                .commit()
        } catch (_: Exception) {
            false
        }
    }
}
