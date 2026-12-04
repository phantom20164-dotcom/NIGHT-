package com.nightai.app

object OfflineLanguageHelper {

    fun explainWord(
        word: String,
        language: VoiceLanguage
    ): String {

        return when (language) {

            VoiceLanguage.HINDI -> {
                "आपने $word शब्द पूछा है।"
            }

            VoiceLanguage.ENGLISH -> {
                "You asked about the word $word."
            }

            VoiceLanguage.JAPANESE -> {
                "単語 $word について質問しました。"
            }
        }
    }

    fun getLearningMode(language: VoiceLanguage): String {
        return when (language) {

            VoiceLanguage.HINDI ->
                "हिंदी सीखने का मोड चालू है।"

            VoiceLanguage.ENGLISH ->
                "English learning mode is active."

            VoiceLanguage.JAPANESE ->
                "日本語学習モードが有効です。"
        }
    }

    fun defaultLanguage(): VoiceLanguage {
        return VoiceLanguage.HINDI
    }
}
