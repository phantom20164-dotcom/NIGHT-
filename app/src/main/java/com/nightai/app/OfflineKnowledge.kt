package com.nightai.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OfflineKnowledge {

    fun answer(question: String): String {
        val text = question.lowercase(Locale.ROOT)

        return when {
            "नमस्ते" in text || "hello" in text ->
                "नमस्ते! मैं NIGHT-AI हूँ।"

            "तुम्हारा नाम" in text ->
                "मेरा नाम NIGHT-AI है।"

            "समय" in text ->
                "अभी समय है " +
                    SimpleDateFormat(
                        "hh:mm a",
                        Locale.getDefault()
                    ).format(Date())

            "तारीख" in text || "आज कौन सा दिन" in text ->
                SimpleDateFormat(
                    "EEEE, dd MMMM yyyy",
                    Locale("hi", "IN")
                ).format(Date())

            "इंटरनेट" in text ->
                "मैं Offline Mode में काम कर रहा हूँ।"

            "तुम क्या कर सकते हो" in text ->
                "मैं उपलब्ध Offline Commands से ऐप खोल सकता हूँ और कुछ सामान्य सवालों के जवाब दे सकता हूँ।"

            else ->
                "इस सवाल का जवाब मेरी Offline जानकारी में अभी उपलब्ध नहीं है।"
        }
    }
}
