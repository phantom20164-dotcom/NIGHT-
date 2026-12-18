
package com.nightai.app

enum class NightResponseType {
    GENERAL,
    EXPLANATION,
    CODE,
    ERROR,
    WARNING,
    SUCCESS
}

data class NightFormattedResponse(
    val title: String,
    val content: String,
    val type: NightResponseType,
    val timestamp: Long = System.currentTimeMillis()
)

class NightResponseFormatter {

    fun format(
        message: String,
        type: NightResponseType = NightResponseType.GENERAL,
        title: String = ""
    ): NightFormattedResponse {

        val cleanMessage = message
            .trim()
            .replace("\r\n", "\n")
            .replace(Regex("\n{3,}"), "\n\n")

        val finalTitle = title.ifBlank {
            when (type) {
                NightResponseType.GENERAL -> "NIGHT AI"
                NightResponseType.EXPLANATION -> "व्याख्या"
                NightResponseType.CODE -> "Code"
                NightResponseType.ERROR -> "Error"
                NightResponseType.WARNING -> "Warning"
                NightResponseType.SUCCESS -> "Success"
            }
        }

        return NightFormattedResponse(
            title = finalTitle,
            content = cleanMessage,
            type = type
        )
    }

    fun formatError(message: String): NightFormattedResponse {
        return format(
            message = message,
            type = NightResponseType.ERROR,
            title = "समस्या"
        )
    }

    fun formatSuccess(message: String): NightFormattedResponse {
        return format(
            message = message,
            type = NightResponseType.SUCCESS,
            title = "सफलता"
        )
    }

    fun formatWarning(message: String): NightFormattedResponse {
        return format(
            message = message,
            type = NightResponseType.WARNING,
            title = "ध्यान दें"
        )
    }

    fun formatCode(code: String): NightFormattedResponse {
        return format(
            message = code,
            type = NightResponseType.CODE,
            title = "Code"
        )
    }

    fun formatExplanation(
        heading: String,
        explanation: String
    ): NightFormattedResponse {
        val content = buildString {
            if (heading.isNotBlank()) {
                appendLine(heading.trim())
                appendLine()
            }
            append(explanation.trim())
        }

        return format(
            message = content,
            type = NightResponseType.EXPLANATION,
            title = "समझाइए"
        )
    }

    fun splitIntoParagraphs(message: String): List<String> {
        return message
            .trim()
            .split(Regex("\n\\s*\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun isEmpty(response: NightFormattedResponse): Boolean {
        return response.content.isBlank()
    }
}
