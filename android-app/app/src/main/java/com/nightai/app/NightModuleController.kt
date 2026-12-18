
package com.nightai.app

import android.content.Context

class NightModuleController(context: Context) {

    private val appContext = context.applicationContext

    val studyAssistant =
        NightStudyAssistant(appContext)

    val businessAssistant =
        NightBusinessAssistant()

    val tradingAssistant =
        NightTradingAssistant()

    val researchEngine =
        NightResearchEngine()

    val writingAssistant =
        NightWritingAssistant()

    val planner =
        NightPlanner(appContext)

    val fileManager =
        NightFileManager(appContext)

    val securityManager =
        NightSecurityManager()

    val taskManager =
        OfflineTaskManager(appContext)

    val personality =
        NightPersonality(appContext)

    val emotionEngine =
        NightEmotionEngine()

    val contextManager =
        NightContextManager(appContext)

    val learningEngine =
        NightLearningEngine(appContext)

    val knowledgeBase =
        NightKnowledgeBase(appContext)

    fun getAvailableModules(): List<String> {
        return listOf(
            "Study Assistant",
            "Business Assistant",
            "Trading Assistant",
            "Research Engine",
            "Writing Assistant",
            "Planner",
            "File Manager",
            "Security Manager",
            "Task Manager",
            "Personality Engine",
            "Emotion Engine",
            "Context Manager",
            "Learning Engine",
            "Knowledge Base"
        )
    }

    fun getModuleCount(): Int {
        return getAvailableModules().size
    }

    fun getModuleStatus(): Map<String, Boolean> {
        return getAvailableModules().associateWith {
            true
        }
    }

    fun buildSystemStatus(): String {
        return """
            NIGHT AI MODULE STATUS

            Total Modules: ${getModuleCount()}

            Study Assistant: Ready
            Business Assistant: Ready
            Trading Assistant: Ready
            Research Engine: Ready
            Writing Assistant: Ready
            Planner: Ready
            File Manager: Ready
            Security Manager: Ready
            Task Manager: Ready
            Personality Engine: Ready
            Emotion Engine: Ready
            Context Manager: Ready
            Learning Engine: Ready
            Knowledge Base: Ready
        """.trimIndent()
    }
}
