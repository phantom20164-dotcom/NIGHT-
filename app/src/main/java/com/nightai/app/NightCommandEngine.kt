package com.nightai.app

import android.content.Context

class NightCommandEngine(context: Context) {

    private val appLauncher = PhoneAppLauncher(context)
    private val musicController = MusicController(context)

    fun execute(command: String): String {
        val text = command.lowercase().trim()

        return when {
            text.contains("अगला गाना") ||
            text.contains("गाना रोक") ||
            text.contains("गाना चलाओ") ||
            text.contains("आवाज बढ़ाओ") ||
            text.contains("आवाज कम करो") ||
            text.contains("volume") ||
            text.contains("next song") ||
            text.contains("pause") ||
            text.contains("play") -> {
                musicController.control(text)
            }

            text.startsWith("खोलो ") ||
            text.startsWith("खोल दो ") ||
            text.startsWith("open ") -> {
                val appName = text
                    .removePrefix("खोलो ")
                    .removePrefix("खोल दो ")
                    .removePrefix("open ")
                    .trim()

                appLauncher.openApp(appName)
            }

            text == "नमस्ते" ->
                "नमस्ते! NIGHT-AI तैयार है।"

            else ->
                "यह कमांड अभी उपलब्ध नहीं है। Online AI से पूछ सकते हैं।"
        }
    }
}
