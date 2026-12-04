package com.nightai.app

import android.content.Context
import java.util.Locale

class OfflineCommandEngine(context: Context) {

    private val commands = NightCommandEngine(context)
    private val knowledge = OfflineKnowledge()

    fun execute(command: String): String {
        val text = command.lowercase(Locale.ROOT).trim()

        if (text.isBlank()) {
            return "कृपया अपनी बात बताइए।"
        }

        val isCommand =
            text.startsWith("खोलो ") ||
            text.startsWith("खोल दो ") ||
            text.startsWith("open ") ||
            "अगला गाना" in text ||
            "गाना चलाओ" in text ||
            "गाना रोक" in text ||
            "आवाज बढ़ाओ" in text ||
            "आवाज कम करो" in text ||
            "next song" in text ||
            "pause" in text ||
            "play" in text

        return if (isCommand) {
            commands.execute(text)
        } else {
            knowledge.answer(text)
        }
    }
}
