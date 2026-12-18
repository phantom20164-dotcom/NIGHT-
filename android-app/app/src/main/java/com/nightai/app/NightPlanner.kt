
package com.nightai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class NightPlanItem(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val scheduledTime: Long,
    val completed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

class NightPlanner(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "night_planner",
        Context.MODE_PRIVATE
    )

    companion object {
        private const val PLANS_KEY = "plan_items"
    }

    fun addPlan(
        title: String,
        description: String = "",
        category: String = "General",
        scheduledTime: Long = 0L
    ): NightPlanItem {

        val item = NightPlanItem(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            description = description.trim(),
            category = category.trim(),
            scheduledTime = scheduledTime
        )

        val plans = getPlans().toMutableList()
        plans.add(item)
        savePlans(plans)

        return item
    }

    fun getPlans(): List<NightPlanItem> {
        val json = prefs.getString(PLANS_KEY, "[]") ?: "[]"

        return try {
            val array = JSONArray(json)
            val result = mutableListOf<NightPlanItem>()

            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)

                result.add(
                    NightPlanItem(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        description = obj.optString("description"),
                        category = obj.optString("category"),
                        scheduledTime = obj.optLong("scheduledTime"),
                        completed = obj.optBoolean("completed"),
                        createdAt = obj.optLong("createdAt")
                    )
                )
            }

            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getPendingPlans(): List<NightPlanItem> {
        return getPlans().filter { !it.completed }
    }

    fun getCompletedPlans(): List<NightPlanItem> {
        return getPlans().filter { it.completed }
    }

    fun getPlansByCategory(category: String): List<NightPlanItem> {
        return getPlans().filter {
            it.category.equals(category.trim(), ignoreCase = true)
        }
    }

    fun completePlan(id: String): Boolean {
        return updatePlanStatus(id, true)
    }

    fun reopenPlan(id: String): Boolean {
        return updatePlanStatus(id, false)
    }

    private fun updatePlanStatus(
        id: String,
        completed: Boolean
    ): Boolean {
        val plans = getPlans().toMutableList()
        val index = plans.indexOfFirst { it.id == id }

        if (index == -1) return false

        plans[index] = plans[index].copy(completed = completed)
        savePlans(plans)

        return true
    }

    fun deletePlan(id: String): Boolean {
        val plans = getPlans().toMutableList()
        val updated = plans.filterNot { it.id == id }

        if (updated.size == plans.size) return false

        savePlans(updated)
        return true
    }

    fun clearCompletedPlans() {
        savePlans(getPendingPlans())
    }

    fun getPlanCount(): Int = getPlans().size

    fun getCompletionCount(): Int = getCompletedPlans().size

    fun buildDailyRoutinePrompt(
        goals: String,
        availableHours: String,
        language: String = "Hindi"
    ): String {
        return """
            You are NIGHT AI Daily Planning Assistant.

            Goals: $goals
            Available Time: $availableHours
            Language: $language

            Create a realistic daily routine.
            Include:
            1. Tasks in time order.
            2. Breaks.
            3. Priority levels.
            4. Reasonable study or work periods.
            5. Time for rest.

            Do not overload the schedule.
        """.trimIndent()
    }

    private fun savePlans(plans: List<NightPlanItem>) {
        val array = JSONArray()

        plans.forEach { plan ->
            val obj = JSONObject().apply {
                put("id", plan.id)
                put("title", plan.title)
                put("description", plan.description)
                put("category", plan.category)
                put("scheduledTime", plan.scheduledTime)
                put("completed", plan.completed)
                put("createdAt", plan.createdAt)
            }

            array.put(obj)
        }

        prefs.edit()
            .putString(PLANS_KEY, array.toString())
            .apply()
    }
}
