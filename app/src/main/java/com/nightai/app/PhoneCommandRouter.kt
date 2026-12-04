package com.nightai.app

import android.content.Context

class PhoneCommandRouter(context: Context) {

    private val appLauncher = PhoneAppLauncher(context)

    fun processCommand(command: String): String {
        val text = command.lowercase().trim()

        val prefixes = listOf(
            "open ",
            "ओपन ",
            "खोलो ",
            "खोल दो ",
            "चालू करो "
        )

        val prefix = prefixes.firstOrNull {
            text.startsWith(it)
        }

        if (prefix != null) {
            val appName = text.removePrefix(prefix).trim()

            if (appName.isNotEmpty()) {
                return appLauncher.openApp(appName)
            }
        }

        return when {
            "नमस्ते" in text || "hello" in text ->
                "नमस्ते! NIGHT-AI आपकी मदद के लिए तैयार है।"

            "तुम कौन हो" in text ->
                "मैं NIGHT-AI हूँ।"

            else ->
                "यह कमांड अभी समझ नहीं आई।"
        }
    }
}
