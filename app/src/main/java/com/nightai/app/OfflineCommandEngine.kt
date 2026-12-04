package com.nightai.app

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OfflineCommandEngine(context: Context) {

    private val commands = NightCommandEngine(context)

    fun execute(command: String): String {
        val text = command.lowercase(Locale.ROOT).trim()

        return when {
            "समय" in text ->
                "अभी समय है " +
                    SimpleDateFormat(
                        "hh:mm a",
                        Locale.getDefault()
                    ).format(Date())

            "नमस्ते" in text || "hello" in text ->
                "नमस्ते! NIGHT-AI Offline Mode में तैयार है।"

            "अगला गाना" in text ||
            "गाना चलाओ" in text ||
            "गाना रोक" in text ||
            "आवाज बढ़ाओ" in text ||
            "आवाज कम करो" in text ||
            text.startsWith("खोलो ") ||
            text.startsWith("खोल दो ") ||
            text.startsWith("open ") ->
                commands.execute(text)

            else ->
                "इंटरनेट उपलब्ध नहीं है। यह काम Offline Mode में अभी संभव नहीं है।"
        }
    }
}
