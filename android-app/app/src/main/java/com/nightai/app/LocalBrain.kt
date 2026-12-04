package com.nightai.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* OFFLINE BRAIN: सामान्य सवाल फोन पर ही हल होंगे */
internal object LocalBrain {

    fun answer(message: String): String? {
        val q = message.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) return null

        val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        val date = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())

        if (q.matches(Regex(".*\\b(time|समय|टाइम|बजे)\\b.*")) ||
            q.contains("kitne baje") || q.contains("what time")) {
            return "अभी $time हो रहे हैं।"
        }

        if (q.contains("date") || q.contains("तारीख") ||
            q.contains("आज कौन सा दिन") || q.contains("aaj ki date") ||
            q.contains("day today")) {
            return "आज $date है।"
        }

        if (q.contains("hello") || q.contains("hi") ||
            q.contains("नमस्ते") || q.contains("नमस्कार") ||
            q.contains("hey")) {
            return "नमस्ते! मैं NIGHT हूँ। बताइए, आज क्या बात करें?"
        }

        if (q.contains("how are you") || q.contains("कैसे हो") ||
            q.contains("kaise ho")) {
            return "मैं ठीक हूँ और आपकी मदद के लिए तैयार हूँ। आप कैसे हैं?"
        }

        if (q.contains("your name") || q.contains("तुम्हारा नाम") ||
            q.contains("tumhara naam") || q.contains("who are you")) {
            return "मेरा नाम NIGHT AI है। मैं आपका फोन असिस्टेंट हूँ।"
        }

        if (q.contains("thank") || q.contains("धन्यवाद") ||
            q.contains("शुक्रिया")) {
            return "आपका स्वागत है! बताइए, और क्या मदद करूँ?"
        }

        if (q.contains("good night") || q.contains("शुभ रात्रि")) {
            return "शुभ रात्रि! आराम कीजिए।"
        }

        if (q.contains("good morning") || q.contains("सुप्रभात")) {
            return "सुप्रभात! आपका दिन अच्छा रहे।"
        }

        if (q.contains("what can you do") ||
            q.contains("क्या कर सकते") ||
            q.contains("tum kya kar sakte")) {
            return "मैं सामान्य बातचीत कर सकता हूँ, समय और तारीख बता सकता हूँ और आपके कहने पर उपलब्ध फोन ऐप खोल सकता हूँ। कठिन सवालों के लिए ऑनलाइन सहायता ले सकता हूँ।"
        }

        return null
    }

    fun appName(message: String): String? {
        val q = message.trim().lowercase(Locale.ROOT)
        val patterns = listOf(
            "open ", "खोलो ", "खोल दो ", "चालू करो ",
            "start ", "launch ", "kholo ", "chalu karo "
        )
        for (p in patterns) {
            if (q.startsWith(p)) {
                return message.trim().substring(p.length).trim()
                    .removeSuffix(" app").removeSuffix(" ऐप")
                    .takeIf { it.isNotBlank() }
            }
        }
        return null
    }
}
