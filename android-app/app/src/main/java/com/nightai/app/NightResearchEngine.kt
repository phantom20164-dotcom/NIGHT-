package com.nightai.app

data class NightResearchSource(
    val title: String,
    val content: String,
    val sourceName: String = "",
    val url: String = ""
)

data class NightResearchReport(
    val topic: String,
    val researchQuestions: List<String>,
    val sources: List<NightResearchSource>,
    val createdAt: Long = System.currentTimeMillis()
)

class NightResearchEngine {

    fun createResearchQuestions(
        topic: String
    ): List<String> {
        val cleanTopic = topic.trim()

        if (cleanTopic.isEmpty()) return emptyList()

        return listOf(
            "What is $cleanTopic?",
            "How does $cleanTopic work?",
            "What are its main features?",
            "What are its advantages and limitations?",
            "What are the latest developments?",
            "Which claims need reliable evidence?"
        )
    }

    fun createReport(
        topic: String,
        sources: List<NightResearchSource>
    ): NightResearchReport {
        return NightResearchReport(
            topic = topic.trim(),
            researchQuestions = createResearchQuestions(topic),
            sources = sources
        )
    }

    fun searchSources(
        sources: List<NightResearchSource>,
        query: String
    ): List<NightResearchSource> {
        val keyword = query.trim()

        if (keyword.isEmpty()) return emptyList()

        return sources.filter {
            it.title.contains(keyword, ignoreCase = true) ||
            it.content.contains(keyword, ignoreCase = true) ||
            it.sourceName.contains(keyword, ignoreCase = true)
        }
    }

    fun buildResearchPrompt(
        topic: String,
        sourceContent: String,
        language: String = "Hindi"
    ): String {
        return """
            You are NIGHT AI Research Assistant.

            Research Topic: $topic
            Provided Source Information:
            $sourceContent

            Response Language: $language

            Prepare a structured research report with:
            1. Introduction.
            2. Main findings.
            3. Supporting evidence.
            4. Different viewpoints.
            5. Limitations and unanswered questions.
            6. Conclusion.
            7. Sources that need further verification.

            Rules:
            - Use only claims supported by the supplied information.
            - Do not invent sources, quotations or statistics.
            - Clearly identify missing information.
            - Separate facts from assumptions.
        """.trimIndent()
    }

    fun buildComparisonPrompt(
        itemA: String,
        itemB: String,
        language: String = "Hindi"
    ): String {
        return """
            Compare these two subjects:

            Subject A: $itemA
            Subject B: $itemB

            Language: $language

            Compare:
            1. Main features.
            2. Similarities.
            3. Differences.
            4. Advantages.
            5. Limitations.
            6. Evidence needed for a fair conclusion.

            Do not invent facts.
        """.trimIndent()
    }

    fun formatSources(
        sources: List<NightResearchSource>
    ): String {
        return sources.mapIndexed { index, source ->
            """
            Source ${index + 1}
            Title: ${source.title}
            Source: ${source.sourceName}
            URL: ${source.url}
            Content: ${source.content}
            """.trimIndent()
        }.joinToString("\n\n")
    }
}
