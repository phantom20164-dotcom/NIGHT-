package com.nightai.app

enum class LanguageMode {
    HINDI,
    ENGLISH,
    JAPANESE
}

data class LanguageReply(
    val language: LanguageMode,
    val text: String
)

object LanguageManager {

    var defaultLanguage = LanguageMode.HINDI

    fun detectLanguage(text: String): LanguageMode {
        return when {
            text.any { it in '\u3040'..'\u30FF' ||
                       it in '\u4E00'..'\u9FFF' } ->
                LanguageMode.JAPANESE

            text.any { it in 'A'..'Z' ||
                       it in 'a'..'z' } ->
                LanguageMode.ENGLISH

            else -> LanguageMode.HINDI
        }
    }

    fun getLanguageName(
        language: LanguageMode
    ): String {
        return when (language) {
            LanguageMode.HINDI -> "Hindi"
            LanguageMode.ENGLISH -> "English"
            LanguageMode.JAPANESE -> "Japanese"
        }
    }

    fun createReply(text: String): LanguageReply {
        return LanguageReply(
            language = detectLanguage(text),
            text = text
        )
    }
}
