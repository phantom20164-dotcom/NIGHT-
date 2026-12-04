package com.nightai.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object OfflineBrain {

    fun reply(message: String): String? {
        val q = message.trim().lowercase(Locale.ROOT)

        val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        val date = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())
        val day = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date())

        return when {
            q.matches(Regex("^(hi|hello|hey|hii|नमस्ते|नमस्कार)[!. ]*$")) ->
                "नमस्ते! 😊 मैं NIGHT हूँ। बताओ, आज क्या बात करें?"

            q.contains("how are you") || q.contains("कैसे हो") ||
                q.contains("कैसा है") || q.contains("kaise ho") ->
                "मैं बिल्कुल तैयार हूँ! 😊 तुम कैसे हो?"

            q.contains("your name") || q.contains("तुम्हारा नाम") ||
                q.contains("नाम क्या है") ->
                "मेरा नाम NIGHT AI है।"

            q.contains("time") || q.contains("समय") || q.contains("कितने बजे") ->
                "अभी समय $time है।"

            q.contains("date") || q.contains("तारीख") || q.contains("आज कौन सी तारीख") ->
                "आज $date है।"

            q.contains("which day") || q.contains("आज कौन सा दिन") ||
                q.contains("आज क्या दिन") ->
                "आज $day है।"

            q.contains("thank") || q.contains("धन्यवाद") || q.contains("शुक्रिया") ->
                "कोई बात नहीं! 😊 मैं मदद के लिए तैयार हूँ।"

            q == "bye" || q.contains("अलविदा") || q.contains("good night") ->
                "ठीक है! फिर बात करेंगे। अपना ध्यान रखना।"

            q.contains("what can you do") || q.contains("तुम क्या कर सकते") ->
                "मैं सामान्य बातचीत कर सकता हूँ, समय और तारीख बता सकता हूँ और उपलब्ध ऑफलाइन सुविधाओं में मदद कर सकता हूँ।"

            q.contains("who made you") || q.contains("तुम्हें किसने बनाया") ->
                "मुझे NIGHT AI प्रोजेक्ट के रूप में बनाया जा रहा है।"

            q.contains("are you offline") || q.contains("इंटरनेट के बिना") ->
                "हाँ! मेरी कुछ बातचीत वाली सुविधाएँ ऑफलाइन चल सकती हैं। बड़े सवालों के लिए इंटरनेट और सर्वर चाहिए।"

            else -> null
        }
    }

    fun fallback(): String =
        "मैं तुम्हारी बात समझ रहा हूँ, लेकिन इसका जवाब अभी मेरी ऑफलाइन जानकारी में नहीं है। सामान्य बातचीत हम जारी रख सकते हैं।"
}
