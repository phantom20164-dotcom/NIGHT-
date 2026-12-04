package com.nightai.app

object OfflineLanguageHelper {

    fun explainEnglish(
        word: String
    ): String {
        return when (word.lowercase().trim()) {
            "hello" ->
                "Hello का अर्थ नमस्ते है। उच्चारण: हेलो।"

            "thank you" ->
                "Thank you का अर्थ धन्यवाद है। उच्चारण: थैंक यू।"

            "good morning" ->
                "Good morning का अर्थ सुप्रभात है।"

            "friend" ->
                "Friend का अर्थ दोस्त है। उच्चारण: फ्रेंड।"

            "beautiful" ->
                "Beautiful का अर्थ सुंदर है। उच्चारण: ब्यूटिफुल।"

            else ->
                "इस शब्द का अर्थ अभी मेरी Offline Dictionary में उपलब्ध नहीं है।"
        }
    }

    fun explainJapanese(
        word: String
    ): String {
        return when (word.trim()) {
            "こんにちは" ->
                "こんにちは (Konnichiwa) का अर्थ नमस्ते है।"

            "ありがとう" ->
                "ありがとう (Arigatou) का अर्थ धन्यवाद है।"

            "さようなら" ->
                "さようなら (Sayounara) का अर्थ अलविदा है।"

            "おはよう" ->
                "おはよう (Ohayou) का अर्थ सुप्रभात है।"

            "友達" ->
                "友達 (Tomodachi) का अर्थ दोस्त है।"

            else ->
                "इस शब्द का अर्थ अभी मेरी Offline Dictionary में उपलब्ध नहीं है।"
        }
    }
}
