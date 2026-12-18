package com.nightai.app

enum class NightWritingType {
    ARTICLE,
    EMAIL,
    STORY,
    APPLICATION,
    SCRIPT,
    SOCIAL_POST,
    SUMMARY,
    GENERAL
}

data class NightWritingRequest(
    val topic: String,
    val type: NightWritingType,
    val language: String = "Hindi",
    val tone: String = "Friendly",
    val length: String = "Medium",
    val extraInstructions: String = ""
)

class NightWritingAssistant {

    fun createRequest(
        topic: String,
        type: NightWritingType,
        language: String = "Hindi",
        tone: String = "Friendly",
        length: String = "Medium",
        extraInstructions: String = ""
    ): NightWritingRequest {
        return NightWritingRequest(
            topic = topic.trim(),
            type = type,
            language = language,
            tone = tone,
            length = length,
            extraInstructions = extraInstructions.trim()
        )
    }

    fun buildWritingPrompt(
        request: NightWritingRequest
    ): String {

        val writingType = when (request.type) {
            NightWritingType.ARTICLE -> "Write an informative article."
            NightWritingType.EMAIL -> "Write a clear and professional email."
            NightWritingType.STORY -> "Write an engaging original story."
            NightWritingType.APPLICATION -> "Write a formal application."
            NightWritingType.SCRIPT -> "Write a well-organized script."
            NightWritingType.SOCIAL_POST -> "Write an engaging social media post."
            NightWritingType.SUMMARY -> "Create a concise and accurate summary."
            NightWritingType.GENERAL -> "Create suitable written content."
        }

        return """
            You are NIGHT AI Writing Assistant.

            Topic: ${request.topic}
            Writing Type: ${request.type}
            Language: ${request.language}
            Tone: ${request.tone}
            Length: ${request.length}

            Task:
            $writingType

            Additional Instructions:
            ${request.extraInstructions}

            Requirements:
            1. Use clear and natural language.
            2. Maintain correct grammar.
            3. Organize the content properly.
            4. Avoid unnecessary repetition.
            5. Do not invent factual information.
            6. Follow the requested tone and length.
        """.trimIndent()
    }

    fun improveWritingPrompt(
        originalText: String,
        improvementGoal: String,
        language: String = "Hindi"
    ): String {
        return """
            You are NIGHT AI Writing Editor.

            Original Text:
            $originalText

            Improvement Goal:
            $improvementGoal

            Response Language: $language

            Improve:
            1. Grammar.
            2. Clarity.
            3. Sentence structure.
            4. Readability.
            5. Flow and consistency.

            Preserve the original meaning.
            Do not add unsupported facts.
        """.trimIndent()
    }

    fun translatePrompt(
        text: String,
        targetLanguage: String
    ): String {
        return """
            You are NIGHT AI Translation Assistant.

            Translate the following text into $targetLanguage.

            Text:
            $text

            Preserve the original meaning and tone.
            Do not add unrelated information.
        """.trimIndent()
    }
}

