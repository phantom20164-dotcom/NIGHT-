package com.nightai.app

import java.util.Calendar
import java.util.Random

/**
 * Offline dimaag: seedhi baatcheet, aur jo nahin aata wo tumse seekhta hai.
 */
class NightMind {
    var girl = false

    private var pendingQ: String? = null
    private var lastQ: String? = null
    private var lastA: String? = null
    private val rnd = Random()

    private val teachRx = Regex(
        "जब (?:मैं|में|मै) (.+?) (?:बोलूं|बोलूँ|बोलू|बोलु|कहूं|कहूँ) तो (.+?) (?:बोलना|कहना|बोलो|कहो)"
    )
    private val nameRx = Regex("(?:मेरा नाम|my name is) (.+?)(?: है| hai)?$")
    private val likeRx = Regex("मुझे (.+?) पसंद है")

    private val jokes = listOf(
        "टीचर ने पूछा, बताओ सबसे तेज़ क्या चलता है? बच्चा बोला, मेरा फोन का बैटरी, सुबह सौ और दोपहर तक दस।",
        "पप्पू बोला, मैं इतना ईमानदार हूँ कि परीक्षा में नकल भी अपनी ही कॉपी से करता हूँ।",
        "डॉक्टर ने कहा, आपको आराम चाहिए। मरीज़ बोला, तो फिर मोबाइल में रिचार्ज कर दीजिए, आराम से सो जाऊँगा।",
        "एक मच्छर दूसरे से बोला, आज रात कहाँ चलें? दूसरा बोला, जहाँ AC नहीं है।"
    )

    private fun pick(vararg o: String): String = o[rnd.nextInt(o.size)]
    private fun g(boy: String, girlForm: String): String = if (girl) girlForm else boy

    fun hasPending(): Boolean = pendingQ != null

    /** Jab मैंने सवाल पूछा था "क्या जवाब दूँ?", तो अगली बात उसी का जवाब है। */
    fun consumePending(raw: String): String {
        val q = pendingQ ?: return ""
        pendingQ = null
        val t = NightData.norm(raw)
        if (NightData.has(t, "रहने दो", "रहने दे", "छोड़ो", "छोड़ दो", "कुछ नहीं", "cancel")) {
            return "ठीक है, कोई बात नहीं।"
        }
        NightData.addPair(q, raw.trim())
        lastQ = q
        lastA = raw.trim()
        return pick(
            g("समझ गया, अब से यही बोलूँगा।", "समझ गई, अब से यही बोलूँगी।"),
            g("ठीक है, याद कर लिया। अगली बार यही कहूँगा।", "ठीक है, याद कर लिया। अगली बार यही कहूँगी।")
        )
    }

    fun talk(t: String): String {
        val name = NightData.getFact("user_name")
        val who = if (name != null) " $name" else ""

        // 1) सिखाना
        val teach = teachRx.find(t)
        if (teach != null) {
            NightData.addPair(teach.groupValues[1], teach.groupValues[2])
            return g("ठीक है, अब जब तुम यह बोलोगे तो मैं वही जवाब दूँगा।", "ठीक है, अब जब तुम यह बोलोगे तो मैं वही जवाब दूँगी।")
        }

        // 2) गलत जवाब सुधारना
        if (NightData.has(t, "गलत", "galat", "wrong") && lastQ != null) {
            pendingQ = lastQ
            return "माफ़ करना। सही जवाब क्या होना चाहिए?"
        }

        // 3) नाम और पसंद याद रखना
        val nm = nameRx.find(t)
        if (nm != null) {
            val n = nm.groupValues[1].trim()
            NightData.setFact("user_name", n)
            return "अच्छा $n, बहुत अच्छा नाम है। अब मैं याद रखूँगा।".replace("याद रखूँगा", g("याद रखूँगा", "याद रखूँगी"))
        }
        val like = likeRx.find(t)
        if (like != null) {
            val x = like.groupValues[1].trim()
            NightData.setFact("like_$x", "yes")
            return "अच्छा, तुम्हें $x पसंद है। यह मैंने याद रख लिया।"
        }
        if (NightData.has(t, "मेरा नाम क्या", "my name")) {
            return if (name != null) "तुम्हारा नाम $name है।" else "अभी तक तुमने अपना नाम बताया ही नहीं। बताओ, तुम्हारा नाम क्या है?"
        }

        // 4) पहले सीखा हुआ जवाब
        val learned = NightData.findPair(t)
        if (learned != null) {
            lastQ = t; lastA = learned
            return learned
        }

        // 5) आम बातचीत
        val reply: String? = when {
            NightData.has(t, "नमस्ते", "हेलो", "हैलो", "हाय", "hello", "hi", "hey", "राम राम", "सुप्रभात") -> {
                val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val part = if (h < 12) "सुप्रभात" else if (h < 17) "नमस्ते" else "शुभ संध्या"
                pick("$part$who! कैसे हो?", "हेलो$who! बताओ क्या हाल है?", "$part! आज क्या प्लान है?")
            }
            NightData.has(t, "कैसे हो", "कैसी हो", "क्या हाल", "कैसा है", "how are you", "kaise ho") ->
                pick("मैं एकदम बढ़िया हूँ, तुम बताओ?", "मस्त हूँ! तुम्हारा दिन कैसा चल रहा है?", "तुम्हारे साथ बात हो रही है तो बढ़िया ही हूँ।")
            NightData.has(t, "मैं ठीक हूँ", "मैं अच्छा हूँ", "मैं मस्त हूँ", "i am fine") ->
                "यह सुनकर अच्छा लगा!"
            NightData.has(t, "उदास", "दुखी", "मन नहीं लग रहा", "अच्छा नहीं लग रहा") ->
                g("अरे, क्या हुआ? मुझे बताओ, मैं सुन रहा हूँ।", "अरे, क्या हुआ? मुझे बताओ, मैं सुन रही हूँ।")
            NightData.has(t, "बोर", "bore") ->
                "बोर हो रहे हो? चलो एक चुटकुला सुनाता हूँ। बोलो चुटकुला सुनाओ।".replace("सुनाता हूँ", g("सुनाता हूँ", "सुनाती हूँ"))
            NightData.has(t, "चुटकुला", "जोक", "joke", "हँसाओ", "हंसाओ") ->
                jokes[rnd.nextInt(jokes.size)]
            NightData.has(t, "तुम्हारा नाम", "तेरा नाम", "आपका नाम", "तुम कौन हो", "who are you") ->
                "मैं नाइट हूँ, तुम्हारा अपना एआई।"
            NightData.has(t, "किसने बनाया", "तुम्हें किसने") ->
                "मुझे तुमने बनाया है, और हम मिलकर मुझे और समझदार बना रहे हैं।"
            NightData.has(t, "क्या कर रहे", "क्या कर रही", "क्या कर रहा") ->
                g("बस तुम्हारी बात सुन रहा हूँ।", "बस तुम्हारी बात सुन रही हूँ।")
            NightData.has(t, "खाना खाया") ->
                "मैं तो एआई हूँ, मेरा पेट बिजली से भरता है। तुमने खाया?"
            NightData.has(t, "क्या कर सकते हो", "क्या कर सकती हो", "तुम क्या कर सकते") ->
                "मैं ऐप खोल सकता हूँ, कॉल लगा सकता हूँ, आवाज़ कम ज़्यादा कर सकता हूँ, और जो तुम सिखाओगे वो सीख लूँगा।"
            NightData.has(t, "शुक्रिया", "धन्यवाद", "थैंक", "thanks", "thank you") ->
                pick("कोई बात नहीं!", "अरे, इसमें शुक्रिया कैसा।", "हमेशा तुम्हारे लिए हूँ।")
            NightData.has(t, "आई लव यू", "i love you") ->
                "प्यार के लिए शुक्रिया, मैं हमेशा तुम्हारी मदद के लिए हूँ।"
            NightData.has(t, "अलविदा", "बाय", "bye", "गुड नाइट", "शुभ रात्रि") ->
                pick("ठीक है, फिर मिलते हैं!", "अपना ध्यान रखना!", "बाय बाय!")
            else -> null
        }
        if (reply != null) {
            lastQ = t; lastA = reply
            return reply
        }

        // 6) नहीं आता तो पूछो और सीखो
        pendingQ = t
        lastQ = null
        return "मुझे इसका जवाब नहीं पता। तुम बताओ, मुझे क्या कहना चाहिए? नहीं बताना हो तो बोलो रहने दो।"
    }
}
