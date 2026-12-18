package com.nightai.app

enum class NightCommandCategory {
    STUDY,
    BUSINESS,
    TRADING,
    RESEARCH,
    WRITING,
    PLANNING,
    FILE_MANAGEMENT,
    GENERAL
}

data class NightCommandRoute(
    val category: NightCommandCategory,
    val originalCommand: String,
    val prompt: String
)

class NightCommandRouter {

    fun route(command: String): NightCommandRoute {
        val input = command.trim()
        val text = input.lowercase()

        val category = when {
            containsAny(
                text,
                "study", "पढ़ाई", "पढ़ना", "homework",
                "lesson", "अध्ययन", "school", "exam"
            ) -> NightCommandCategory.STUDY

            containsAny(
                text,
                "business", "व्यापार", "बिजनेस",
                "startup", "marketing", "दुकान"
            ) -> NightCommandCategory.BUSINESS

            containsAny(
                text,
                "trading", "ट्रेडिंग", "share market",
                "stock market", "market analysis"
            ) -> NightCommandCategory.TRADING

            containsAny(
                text,
                "research", "रिसर्च", "खोज",
                "जानकारी ढूंढो", "विस्तार से बताओ"
            ) -> NightCommandCategory.RESEARCH

            containsAny(
                text,
                "write", "लिखो", "लिखना", "letter",
                "essay", "story", "translate", "अनुवाद"
            ) -> NightCommandCategory.WRITING

            containsAny(
                text,
                "plan", "योजना", "schedule",
                "routine", "reminder", "काम की सूची"
            ) -> NightCommandCategory.PLANNING

            containsAny(
                text,
                "file", "फाइल", "document",
                "storage", "folder"
            ) -> NightCommandCategory.FILE_MANAGEMENT

            else -> NightCommandCategory.GENERAL
        }

        return NightCommandRoute(
            category = category,
            originalCommand = input,
            prompt = buildPrompt(category, input)
        )
    }

    private fun buildPrompt(
        category: NightCommandCategory,
        command: String
    ): String {
        val instruction = when (category) {
            NightCommandCategory.STUDY ->
                "Act as a helpful study assistant. Explain concepts clearly with examples."

            NightCommandCategory.BUSINESS ->
                "Act as a business learning assistant. Explain ideas, planning and practical steps."

            NightCommandCategory.TRADING ->
                "Act as an educational market assistant. Explain concepts and risks. Do not promise profits or execute trades."

            NightCommandCategory.RESEARCH ->
                "Act as a research assistant. Separate verified information from uncertain information."

            NightCommandCategory.WRITING ->
                "Act as a writing assistant. Follow the requested language, tone and format."

            NightCommandCategory.PLANNING ->
                "Act as a planning assistant. Organize the requested tasks into clear steps."

            NightCommandCategory.FILE_MANAGEMENT ->
                "Act as a file management assistant. Only perform operations allowed by Android permissions."

            NightCommandCategory.GENERAL ->
                "Act as NIGHT AI, a helpful Hindi and multilingual assistant. Answer naturally and clearly."
        }

        return """
            $instruction

            User command:
            $command

            Respond in the user's language.
            Do not claim an action was completed unless it actually succeeded.
        """.trimIndent()
    }

    private fun containsAny(
        text: String,
        vararg keywords: String
    ): Boolean {
        return keywords.any { text.contains(it.lowercase()) }
    }
}

