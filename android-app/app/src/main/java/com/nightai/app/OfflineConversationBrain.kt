
package com.nightai.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object OfflineConversationBrain {

    fun answer(message: String): String? {

        val q = message.trim().lowercase(Locale.ROOT)

        if (q.isBlank()) return null

        val time = SimpleDateFormat(
            "hh:mm a",
            Locale.getDefault()
        ).format(Date())

        val date = SimpleDateFormat(
            "dd MMMM yyyy",
            Locale.getDefault()
        ).format(Date())

        val day = SimpleDateFormat(
            "EEEE",
            Locale.getDefault()
        ).format(Date())

        return when {

            // Greetings
            q in listOf(
                "hi", "hello", "hey", "hii",
                "नमस्ते", "नमस्कार", "हेलो"
            ) ->
                "नमस्ते! मैं NIGHT हूँ। बताइए, आज मैं आपकी क्या मदद करूँ?"

            q.contains("good morning") ||
            q.contains("सुप्रभात") ->
                "सुप्रभात! आपका दिन अच्छा रहे।"

            q.contains("good night") ||
            q.contains("शुभ रात्रि") ->
                "शुभ रात्रि! आराम कीजिए।"

            q.contains("bye") ||
            q.contains("अलविदा") ->
                "ठीक है! फिर बात करेंगे। अपना ध्यान रखिए।"

            // Conversation
            q.contains("कैसे हो") ||
            q.contains("कैसा है") ||
            q.contains("how are you") ||
            q.contains("kaise ho") ->
                "मैं तैयार हूँ और आपकी मदद कर सकता हूँ। आप कैसे हैं?"

            q.contains("तुम कौन हो") ||
            q.contains("who are you") ||
            q.contains("tum kaun ho") ->
                "मैं NIGHT AI हूँ, आपका Offline और Online Assistant।"

            q.contains("तुम्हारा नाम") ||
            q.contains("your name") ->
                "मेरा नाम NIGHT AI है।"

            q.contains("किसने बनाया") ||
            q.contains("who made you") ->
                "मुझे NIGHT AI प्रोजेक्ट के रूप में बनाया जा रहा है।"

            q.contains("धन्यवाद") ||
            q.contains("शुक्रिया") ||
            q.contains("thank you") ||
            q.contains("thanks") ->
                "आपका स्वागत है! मैं आपकी मदद के लिए तैयार हूँ।"

            // Capabilities
            q.contains("तुम क्या कर सकते") ||
            q.contains("what can you do") ->
                "मैं सामान्य बातचीत कर सकता हूँ, समय और तारीख बता सकता हूँ, उपलब्ध फोन कमांड चला सकता हूँ और इंटरनेट मिलने पर Online AI से जवाब ले सकता हूँ।"

            q.contains("ऑफलाइन") ||
            q.contains("offline") ||
            q.contains("इंटरनेट के बिना") ->
                "मैं बिना इंटरनेट के अपने उपलब्ध Offline Functions चला सकता हूँ। लेकिन हर सामान्य सवाल का जवाब देने के लिए अभी मेरे पास पूरी Offline जानकारी नहीं है।"

            // Time and date
            q.contains("समय बताओ") ||
            q.contains("कितने बजे") ||
            q.contains("what time") ||
            q.contains("current time") ||
            q.contains("kitne baje") ->
                "अभी समय $time है।"

            q.contains("तारीख") ||
            q.contains("आज कौन सी तारीख") ||
            q.contains("what is the date") ||
            q.contains("today's date") ->
                "आज $date है।"

            q.contains("आज कौन सा दिन") ||
            q.contains("आज क्या दिन") ||
            q.contains("which day") ||
            q.contains("what day") ->
                "आज $day है।"

            // General knowledge
            q.contains("भारत की राजधानी") ||
            q.contains("capital of india") ->
                "भारत की राजधानी नई दिल्ली है।"

            q.contains("जापान की राजधानी") ||
            q.contains("capital of japan") ->
                "जापान की राजधानी टोक्यो है।"

            q.contains("भारत की मुद्रा") ||
            q.contains("currency of india") ->
                "भारत की मुद्रा भारतीय रुपया है।"

            q.contains("जापान की मुद्रा") ||
            q.contains("currency of japan") ->
                "जापान की मुद्रा येन है।"

            q.contains("पानी का सूत्र") ||
            q.contains("formula of water") ->
                "पानी का रासायनिक सूत्र H2O है।"

            q.contains("सूर्य के सबसे नजदीक") ||
            q.contains("closest planet to the sun") ->
                "बुध ग्रह सूर्य के सबसे नजदीक है।"

            q.contains("सबसे बड़ा ग्रह") ||
            q.contains("largest planet") ->
                "बृहस्पति हमारे सौरमंडल का सबसे बड़ा ग्रह है।"

            q.contains("पृथ्वी का उपग्रह") ||
            q.contains("earth satellite") ->
                "चंद्रमा पृथ्वी का प्राकृतिक उपग्रह है।"

            // Basic science
            q.contains("पौधे भोजन कैसे") ||
            q.contains("photosynthesis") ->
                "पौधे प्रकाश संश्लेषण की प्रक्रिया से सूर्य के प्रकाश की मदद से अपना भोजन बनाते हैं।"

            q.contains("मानव शरीर में कितनी हड्डियाँ") ||
            q.contains("bones in human body") ->
                "एक सामान्य वयस्क मानव शरीर में 206 हड्डियाँ होती हैं।"

            // Study help
            q.contains("noun kya hai") ||
            q.contains("what is noun") ||
            q.contains("संज्ञा क्या है") ->
                "Noun यानी संज्ञा। किसी व्यक्ति, स्थान, वस्तु या विचार के नाम को Noun कहते हैं। जैसे: Ram, Delhi, Book और Honesty।"

            q.contains("verb kya hai") ||
            q.contains("what is verb") ||
            q.contains("क्रिया क्या है") ->
                "Verb यानी क्रिया। किसी काम या अवस्था को बताने वाले शब्द को Verb कहते हैं। जैसे: Eat, Run, Read और Write।"

            // Fun
            q.contains("चुटकुला") ||
            q.contains("joke") ->
                "कंप्यूटर डॉक्टर के पास गया। डॉक्टर ने पूछा क्या हुआ? कंप्यूटर बोला: मेरे बहुत सारे Tabs खुले हैं!"

            // Help
            q.contains("मदद चाहिए") ||
            q.contains("help me") ->
                "ज़रूर! बताइए आपको किस चीज़ में मदद चाहिए?"

            else -> null
        }
    }
}
