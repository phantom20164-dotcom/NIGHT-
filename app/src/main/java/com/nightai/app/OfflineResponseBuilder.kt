package com.nightai.app

object OfflineResponseBuilder {

    fun respond(message: String): String {
        val text = message.trim().lowercase()

        if (text.isEmpty()) {
            return "कृपया कुछ बोलिए।"
        }

        return when {
            text.contains("नमस्ते") ||
            text.contains("नमस्कार") ||
            text.contains("hello") ||
            text.contains("hi") ->
                "नमस्ते! मैं NIGHT-AI हूँ। बताइए, मैं आपकी क्या मदद करूँ?"

            text.contains("तुम कौन") ||
            text.contains("who are you") ->
                "मैं NIGHT-AI हूँ, आपका AI सहायक।"

            text.contains("समय") ||
            text.contains("time") ->
                "अभी समय ${java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date())} है।"

            text.contains("जापानी") ||
            text.contains("japanese") ->
                "मैं आपको जापानी शब्द, उनका उच्चारण और हिंदी अर्थ समझा सकता हूँ।"

            text.contains("अंग्रेज़ी") ||
            text.contains("english") ->
                "मैं आपको अंग्रेज़ी शब्द और उनका हिंदी अर्थ समझा सकता हूँ।"

            else ->
                "अभी मैं Offline Mode में हूँ। इस सवाल का जवाब देने के लिए इंटरनेट कनेक्शन चाहिए।"
        }
    }
}
