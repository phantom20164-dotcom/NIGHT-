
package com.nightai.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object OfflineConversationBrain {

    fun answer(message: String): String? {

        val q = message.trim().lowercase(Locale.ROOT)

        if (q.isBlank()) return null

        return when {

            q in listOf("hi", "hello", "hey", "नमस्ते", "नमस्कार", "हेलो") ->
                "नमस्ते! मैं NIGHT हूँ। बताइए, आज मैं आपकी क्या मदद करूँ?"

            q.contains("कैसे हो") ||
            q.contains("how are you") ->
                "मैं तैयार हूँ! आप बताइए, कैसे हैं?"

            q.contains("तुम कौन हो") ||
            q.contains("who are you") ->
                "मैं NIGHT AI हूँ, आपका Offline और Online Assistant।"

            q.contains("तुम क्या कर सकते") ||
            q.contains("what can you do") ->
                "मैं बातचीत कर सकता हूँ, फोन के उपलब्ध फीचर्स नियंत्रित कर सकता हूँ, समय बता सकता हूँ और आपकी याद दिलाने वाली बातें संभालने में मदद कर सकता हूँ।"

            q.contains("समय बताओ") ||
            q.contains("कितने बजे") ||
            q.contains("what time") ->
                "अभी समय ${
                    SimpleDateFormat(
                        "hh:mm a",
                        Locale.getDefault()
                    ).format(Date())
                } है।"

            q.contains("तारीख बताओ") ||
            q.contains("आज की तारीख") ||
            q.contains("what is the date") ->
                "आज ${
                    SimpleDateFormat(
                        "dd MMMM yyyy",
                        Locale.getDefault()
                    ).format(Date())
                } है।"

            q.contains("भारत की राजधानी") ||
            q.contains("capital of india") ->
                "भारत की राजधानी नई दिल्ली है।"

            q.contains("पानी का सूत्र") ||
            q.contains("formula of water") ->
                "पानी का रासायनिक सूत्र H2O है।"

            q.contains("धन्यवाद") ||
            q.contains("thank you") ->
                "आपका स्वागत है! मैं आपकी मदद के लिए तैयार हूँ।"

            q.contains("चुटकुला") ||
            q.contains("joke") ->
                "कंप्यूटर डॉक्टर के पास गया। डॉक्टर ने पूछा क्या हुआ? कंप्यूटर बोला: बहुत सारे Tabs खुले हैं!"

            q.contains("ऑफलाइन") ||
            q.contains("offline") ->
                "मैं बिना इंटरनेट के भी अपने उपलब्ध Offline Functions से काम कर सकता हूँ।"

            else -> null
        }
    }
}
