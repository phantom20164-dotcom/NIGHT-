
package com.nightai.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object OfflineBrain {

    private val greetings = listOf(
        "नमस्ते! मैं NIGHT AI हूँ। बताइए, आज क्या मदद करूँ?",
        "हेलो! आपका NIGHT AI तैयार है। क्या बात करें?",
        "स्वागत है! बताइए, मैं आपकी क्या सहायता कर सकता हूँ?"
    )

    fun reply(message: String): String? {
        val q = normalize(message)

        if (q.isBlank()) return null

        val time = format("hh:mm a")
        val date = format("dd MMMM yyyy")
        val day = format("EEEE")

        return when {

            // GREETINGS
            q.matches(
                Regex("^(hi|hello|hey|hii|नमस्ते|नमस्कार|हेलो|हाय)[!. ]*$")
            ) -> greetings.random()

            q.contains("how are you") ||
            q.contains("कैसे हो") ||
            q.contains("कैसी हो") ||
            q.contains("kaise ho") ->
                "मैं बिल्कुल तैयार हूँ! आप बताइए, आपका दिन कैसा चल रहा है?"

            // IDENTITY
            q.contains("your name") ||
            q.contains("तुम्हारा नाम") ||
            q.contains("नाम क्या है") ||
            q.contains("who are you") ->
                "मेरा नाम NIGHT AI है। मैं आपका Offline Phone Assistant हूँ।"

            q.contains("who made you") ||
            q.contains("तुम्हें किसने बनाया") ->
                "मुझे NIGHT AI प्रोजेक्ट के रूप में विकसित किया जा रहा है।"

            // DATE AND TIME
            q == "time" ||
            q.contains("what time") ||
            q.contains("समय बताओ") ||
            q.contains("कितने बजे") ->
                "अभी समय $time है।"

            q.contains("what is the date") ||
            q.contains("आज की तारीख") ||
            q.contains("तारीख बताओ") ->
                "आज $date है।"

            q.contains("which day") ||
            q.contains("आज कौन सा दिन") ||
            q.contains("आज क्या दिन") ->
                "आज $day है।"

            // BASIC KNOWLEDGE
            q.contains("capital of india") ||
            q.contains("भारत की राजधानी") ->
                "भारत की राजधानी नई दिल्ली है।"

            q.contains("capital of japan") ||
            q.contains("जापान की राजधानी") ->
                "जापान की राजधानी टोक्यो है।"

            q.contains("chemical formula of water") ||
            q.contains("पानी का सूत्र") ->
                "पानी का रासायनिक सूत्र H₂O है।"

            q.contains("largest planet") ||
            q.contains("सबसे बड़ा ग्रह") ->
                "बृहस्पति हमारे सौरमंडल का सबसे बड़ा ग्रह है।"

            q.contains("earth satellite") ||
            q.contains("पृथ्वी का उपग्रह") ->
                "चंद्रमा पृथ्वी का प्राकृतिक उपग्रह है।"

            q.contains("photosynthesis") ||
            q.contains("प्रकाश संश्लेषण") ->
                "प्रकाश संश्लेषण वह प्रक्रिया है जिसमें हरे पौधे सूर्य के प्रकाश की सहायता से अपना भोजन बनाते हैं।"

            // ENGLISH LEARNING
            q.contains("what is noun") ||
            q.contains("noun kya hai") ||
            q.contains("संज्ञा क्या है") ->
                "Noun यानी संज्ञा। किसी व्यक्ति, स्थान, वस्तु या विचार के नाम को Noun कहते हैं। उदाहरण: Ram, Delhi, Book।"

            q.contains("what is verb") ||
            q.contains("verb kya hai") ||
            q.contains("क्रिया क्या है") ->
                "Verb यानी क्रिया। काम या अवस्था बताने वाले शब्द Verb कहलाते हैं। उदाहरण: Eat, Run, Read।"

            // JAPANESE BASICS
            q.contains("こんにちは") ->
                "こんにちは (Konnichiwa) का अर्थ है नमस्ते।"

            q.contains("ありがとう") ->
                "ありがとう (Arigatou) का अर्थ है धन्यवाद।"

            q.contains("おはよう") ->
                "おはよう (Ohayou) का अर्थ है सुप्रभात।"

            // CONVERSATION
            q.contains("thank") ||
            q.contains("धन्यवाद") ||
            q.contains("शुक्रिया") ->
                "आपका स्वागत है! मैं आपकी मदद के लिए तैयार हूँ।"

            q == "bye" ||
            q.contains("अलविदा") ||
            q.contains("good night") ->
                "ठीक है! जब भी जरूरत हो, NIGHT AI को बुला सकते हैं।"

            q.contains("joke") ||
            q.contains("चुटकुला") ||
            q.contains("मजाक") ->
                "टीचर: बताओ कंप्यूटर को ठंड क्यों लगती है? विद्यार्थी: क्योंकि उसकी Windows खुली रहती हैं!"

            // CAPABILITIES
            q.contains("what can you do") ||
            q.contains("तुम क्या कर सकते") ->
                "मैं Offline बातचीत, सामान्य जानकारी, समय, तारीख और उपलब्ध Phone Commands में मदद कर सकता हूँ। Local AI Model जुड़ने पर मेरी क्षमताएँ और बढ़ेंगी।"

            q.contains("are you offline") ||
            q.contains("इंटरनेट के बिना") ||
            q.contains("offline mode") ->
                "मेरी उपलब्ध Offline सुविधाएँ बिना इंटरनेट के काम कर सकती हैं। अधिक बुद्धिमान जवाबों के लिए Local AI Model भी जोड़ना होगा।"

            q.contains("bore") ||
            q.contains("बोर") ->
                "चलिए कुछ नया सीखते हैं! आप मुझसे विज्ञान, गणित, अंग्रेज़ी या जापानी के सवाल पूछ सकते हैं।"

            // UNKNOWN QUESTIONS
            else -> null
        }
    }

    fun fallback(): String =
        "मैं आपकी बात समझ रहा हूँ, लेकिन इसका सही जवाब अभी मेरी Offline Knowledge में उपलब्ध नहीं है।"

    private fun normalize(value: String): String {
        return value.lowercase(Locale.ROOT)
            .replace('०', '0')
            .replace('१', '1')
            .replace('२', '2')
            .replace('३', '3')
            .replace('४', '4')
            .replace('५', '5')
            .replace('६', '6')
            .replace('७', '7')
            .replace('८', '8')
            .replace('९', '9')
            .trim()
    }

    private fun format(pattern: String): String {
        return SimpleDateFormat(
            pattern,
            Locale.getDefault()
        ).format(Date())
    }
}
