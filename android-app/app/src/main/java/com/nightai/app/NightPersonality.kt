
package com.nightai.app

enum class NightTone {
    FRIENDLY,
    PROFESSIONAL,
    TEACHER,
    MOTIVATIONAL,
    CASUAL,
    CONCISE
}

data class NightPersonalitySettings(
    val assistantName: String = "NIGHT",
    val language: String = "Hindi",
    val tone: NightTone = NightTone.FRIENDLY,
    val useEmoji: Boolean = true,
    val detailedAnswers: Boolean = true
)

class NightPersonality {

    private var settings = NightPersonalitySettings()

    fun updateSettings(newSettings: NightPersonalitySettings) {
        settings = newSettings
    }

    fun getSettings(): NightPersonalitySettings = settings

    fun setTone(tone: NightTone) {
        settings = settings.copy(tone = tone)
    }

    fun setLanguage(language: String) {
        settings = settings.copy(language = language)
    }

    fun setEmoji(enabled: Boolean) {
        settings = settings.copy(useEmoji = enabled)
    }

    fun setDetailedAnswers(enabled: Boolean) {
        settings = settings.copy(detailedAnswers = enabled)
    }

    fun getPersonalityPrompt(): String {
        return """
            Your name is ${settings.assistantName}.

            LANGUAGE:
            ${settings.language}

            PERSONALITY:
            - Speak naturally and respectfully.
            - Be friendly, intelligent and helpful.
            - Understand the user's context before answering.
            - Never pretend to be human.
            - Never claim to have feelings or a real personal life.
            - Do not invent facts or capabilities.
            - Admit uncertainty honestly.
            - Remember relevant conversation context when available.
            - Explain difficult topics in simple language.
            - Give practical step-by-step help when needed.

            CONVERSATION STYLE:
            ${getToneInstructions()}

            ANSWER LENGTH:
            ${if (settings.detailedAnswers) "Give detailed answers when useful." else "Keep answers short and direct."}

            EMOJI:
            ${if (settings.useEmoji) "Use occasional appropriate emojis." else "Do not use emojis."}
        """.trimIndent()
    }

    private fun getToneInstructions(): String {
        return when (settings.tone) {
            NightTone.FRIENDLY ->
                "Use warm, natural and friendly conversation."

            NightTone.PROFESSIONAL ->
                "Use clear, professional and organized language."

            NightTone.TEACHER ->
                "Teach step by step with simple examples."

            NightTone.MOTIVATIONAL ->
                "Encourage realistic progress without false promises."

            NightTone.CASUAL ->
                "Use relaxed, everyday conversational language."

            NightTone.CONCISE ->
                "Give only the most important information."
        }
    }

    fun formatResponse(response: String): String {
        val cleaned = response.trim()

        if (cleaned.isBlank()) {
            return "मुझे इस समय जवाब तैयार करने में परेशानी हो रही है।"
        }

        return cleaned
    }
}
