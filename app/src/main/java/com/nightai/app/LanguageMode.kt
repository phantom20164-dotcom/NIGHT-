package com.nightai.app

enum class LanguageMode {
    HINDI_DEFAULT,
    ENGLISH_LEARNING,
    JAPANESE_LEARNING,
    ENGLISH_CONVERSATION,
    JAPANESE_CONVERSATION
}

object LanguageModeManager {

    var currentMode: LanguageMode =
        LanguageMode.HINDI_DEFAULT

    fun setHindiDefault() {
        currentMode = LanguageMode.HINDI_DEFAULT
    }

    fun learnEnglish() {
        currentMode = LanguageMode.ENGLISH_LEARNING
    }

    fun learnJapanese() {
        currentMode = LanguageMode.JAPANESE_LEARNING
    }

    fun speakEnglish() {
        currentMode = LanguageMode.ENGLISH_CONVERSATION
    }

    fun speakJapanese() {
        currentMode = LanguageMode.JAPANESE_CONVERSATION
    }

    fun getReplyLanguage(): String {
        return when (currentMode) {
            LanguageMode.ENGLISH_CONVERSATION -> "en"
            LanguageMode.JAPANESE_CONVERSATION -> "ja"
            else -> "hi"
        }
    }

    fun isLearningMode(): Boolean {
        return currentMode == LanguageMode.ENGLISH_LEARNING ||
               currentMode == LanguageMode.JAPANESE_LEARNING
    }
}
