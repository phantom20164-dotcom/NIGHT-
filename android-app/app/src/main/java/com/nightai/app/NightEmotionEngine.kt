
package com.nightai.app

enum class NightEmotion {
    HAPPY,
    SAD,
    ANGRY,
    STRESSED,
    CONFUSED,
    EXCITED,
    NEUTRAL
}

data class EmotionResult(
    val emotion: NightEmotion,
    val confidence: Float,
    val detectedWords: List<String>,
    val suggestedTone: NightTone
)

class NightEmotionEngine {

    private val emotionWords = mapOf(
        NightEmotion.HAPPY to listOf(
            "खुश", "अच्छा लगा", "मजा आया",
            "happy", "great", "wonderful", "glad"
        ),

        NightEmotion.SAD to listOf(
            "दुख", "उदास", "अकेला", "रोना",
            "sad", "lonely", "upset", "unhappy"
        ),

        NightEmotion.ANGRY to listOf(
            "गुस्सा", "नाराज", "परेशान",
            "angry", "furious", "annoyed"
        ),

        NightEmotion.STRESSED to listOf(
            "तनाव", "थक गया", "चिंता",
            "stress", "worried", "overwhelmed"
        ),

        NightEmotion.CONFUSED to listOf(
            "समझ नहीं", "कन्फ्यूज", "पता नहीं",
            "confused", "unclear", "don't understand"
        ),

        NightEmotion.EXCITED to listOf(
            "उत्साहित", "शानदार", "कमाल",
            "excited", "amazing", "awesome"
        )
    )

    fun analyze(message: String): EmotionResult {
        val text = message.lowercase().trim()

        if (text.isBlank()) {
            return neutralResult()
        }

        val scores = mutableMapOf<NightEmotion, Int>()
        val detected = mutableMapOf<NightEmotion, List<String>>()

        emotionWords.forEach { (emotion, words) ->
            val matches = words.filter { word ->
                text.contains(word)
            }

            scores[emotion] = matches.size
            detected[emotion] = matches
        }

        val best = scores.maxByOrNull { it.value }

        if (best == null || best.value == 0) {
            return neutralResult()
        }

        val emotion = best.key
        val matches = detected[emotion].orEmpty()

        val confidence = (
            matches.size.toFloat() / 3f
        ).coerceIn(0.1f, 0.9f)

        return EmotionResult(
            emotion = emotion,
            confidence = confidence,
            detectedWords = matches,
            suggestedTone = suggestedTone(emotion)
        )
    }

    private fun suggestedTone(emotion: NightEmotion): NightTone {
        return when (emotion) {
            NightEmotion.HAPPY -> NightTone.FRIENDLY
            NightEmotion.SAD -> NightTone.FRIENDLY
            NightEmotion.ANGRY -> NightTone.CALM_FALLBACK()
            NightEmotion.STRESSED -> NightTone.FRIENDLY
            NightEmotion.CONFUSED -> NightTone.TEACHER
            NightEmotion.EXCITED -> NightTone.MOTIVATIONAL
            NightEmotion.NEUTRAL -> NightTone.FRIENDLY
        }
    }

    private fun neutralResult(): EmotionResult {
        return EmotionResult(
            emotion = NightEmotion.NEUTRAL,
            confidence = 0f,
            detectedWords = emptyList(),
            suggestedTone = NightTone.FRIENDLY
        )
    }
}

private fun NightTone.Companion.CALM_FALLBACK(): NightTone {
    return NightTone.PROFESSIONAL
}
