
package com.nightai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OfflineAssistant(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "night_offline_brain",
        Context.MODE_PRIVATE
    )

    private val history = JSONArray()

    init {
        loadHistory()
    }

    @Synchronized
    private fun loadHistory() {
        try {
            val saved = JSONArray(prefs.getString("chat_history", "[]"))
            for (i in 0 until saved.length()) {
                val item = saved.optJSONObject(i) ?: continue
                history.put(item)
            }
        } catch (_: Exception) {
            while (history.length() > 0) {
                history.remove(0)
            }
        }
    }

    @Synchronized
    fun reply(message: String): String {
        val input = message.trim()

        if (input.isBlank()) {
            return "जी, बताइए क्या पूछना है?"
        }

        val q = normalize(input)

        val answer = when {

            // PERSONAL MEMORY
            q.startsWith("याद रखो") ||
            q.startsWith("याद रखना") ||
            q.startsWith("remember") -> {

                val content = input
                    .replaceFirst(
                        Regex(
                            "^(याद रखो|याद रखना|remember)\\s*",
                            RegexOption.IGNORE_CASE
                        ),
                        ""
                    )
                    .trim()

                if (content.isBlank()) {
                    "बताइए, मुझे क्या याद रखना है?"
                } else {
                    saveFact(content)
                    "ठीक है। यह जानकारी NIGHT AI की Offline Memory में सेव कर दी गई है।"
                }
            }

            q.contains("मुझे क्या याद") ||
            q.contains("याद दिलाओ") ||
            q.contains("मेरी यादें") ||
            q.contains("what do you remember") -> {

                val facts = getFacts()

                if (facts.isEmpty()) {
                    "अभी मेरी Offline Memory में कोई व्यक्तिगत जानकारी सेव नहीं है।"
                } else {
                    "मुझे ये बातें याद हैं:\n" +
                        facts.joinToString("\n") { "• $it" }
                }
            }

            // GREETINGS
            q in listOf(
                "hi", "hello", "hey", "hii",
                "नमस्ते", "नमस्कार", "हेलो", "हाय"
            ) ->
                "नमस्ते! मैं NIGHT AI हूँ। बताइए, आज क्या मदद करूँ?"

            q.contains("कैसे हो") ||
            q.contains("कैसी हो") ||
            q.contains("how are you") ||
            q.contains("kaise ho") ->
                "मैं बिल्कुल तैयार हूँ! आप बताइए, आज आपका दिन कैसा रहा?"

            q.contains("तुम कौन") ||
            q.contains("तुम्हारा नाम") ||
            q.contains("who are you") ->
                "मैं NIGHT AI हूँ। आपका Offline और Online Assistant।"

            q.contains("मुझे जानते") ||
            q.contains("do you know me") ->
                "मैं अपनी सेव की हुई Offline Memory और उपलब्ध बातचीत के आधार पर आपको समझने की कोशिश करता हूँ।"

            // TIME AND DATE
            q.contains("कितने बजे") ||
            q.contains("समय बताओ") ||
            q.contains("what time") ||
            q == "time" ->
                "अभी समय ${format("hh:mm a")} है।"

            q.contains("आज की तारीख") ||
            q.contains("तारीख बताओ") ||
            q.contains("what is the date") ->
                "आज ${format("dd MMMM yyyy")} है।"

            q.contains("आज कौन सा दिन") ||
            q.contains("which day") ->
                "आज ${format("EEEE")} है।"

            // MATHEMATICS
            isMathQuestion(q) ->
                calculate(q)

            // GENERAL KNOWLEDGE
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
            q.contains("chemical formula of water") ->
                "पानी का रासायनिक सूत्र H₂O है।"

            q.contains("कंप्यूटर क्या") ||
            q.contains("what is computer") ->
                "कंप्यूटर एक इलेक्ट्रॉनिक मशीन है जो डेटा को प्रोसेस करके जानकारी देता है।"

            q.contains("सूर्य किस दिशा") ->
                "सूर्य सामान्यतः पूर्व दिशा में उगता हुआ दिखाई देता है और पश्चिम में अस्त होता है।"

            q.contains("सबसे बड़ा ग्रह") ||
            q.contains("largest planet") ->
                "बृहस्पति हमारे सौरमंडल का सबसे बड़ा ग्रह है।"

            q.contains("पृथ्वी का उपग्रह") ||
            q.contains("earth satellite") ->
                "चंद्रमा पृथ्वी का प्राकृतिक उपग्रह है।"

            // STUDY HELP
            q.contains("noun kya hai") ||
            q.contains("what is noun") ||
            q.contains("संज्ञा क्या है") ->
                "Noun यानी संज्ञा। किसी व्यक्ति, स्थान, वस्तु या विचार के नाम को Noun कहते हैं। जैसे: Ram, Delhi, Book और Honesty।"

            q.contains("verb kya hai") ||
            q.contains("what is verb") ||
            q.contains("क्रिया क्या है") ->
                "Verb यानी क्रिया। किसी काम या अवस्था को बताने वाले शब्द को Verb कहते हैं। जैसे: Eat, Run, Read और Write।"

            q.contains("photosynthesis") ||
            q.contains("पौधे भोजन कैसे") ->
                "पौधे प्रकाश संश्लेषण की प्रक्रिया से सूर्य के प्रकाश की मदद से अपना भोजन बनाते हैं।"

            // CONVERSATION
            q.contains("धन्यवाद") ||
            q.contains("शुक्रिया") ||
            q.contains("thank you") ||
            q.contains("thanks") ->
                "आपका स्वागत है! मैं आपकी मदद के लिए तैयार हूँ।"

            q.contains("मजाक") ||
            q.contains("चुटकुला") ||
            q.contains("joke") ->
                "एक कंप्यूटर ने दूसरे से पूछा: तुम इतने शांत क्यों हो? दूसरा बोला: मेरे अंदर बहुत सारे विचार हैं, लेकिन RAM कम है!"

            q.contains("तुम क्या कर सकते") ||
            q.contains("what can you do") ->
                "मैं Offline बातचीत, Memory, समय, तारीख, गणना और ऐप में उपलब्ध Phone Commands में मदद कर सकता हूँ।"

            q.contains("इंटरनेट के बिना") ||
            q.contains("offline mode") ->
                "मैं बिना इंटरनेट के उपलब्ध Offline सुविधाएँ चला सकता हूँ। अधिक बुद्धिमान जवाबों के लिए आगे Local AI Model भी जोड़ा जाएगा।"

            q.contains("बोर") ->
                "चलिए कुछ बात करते हैं! आप मुझसे सवाल पूछ सकते हैं या कोई काम बता सकते हैं।"

            q.contains("अलविदा") ||
            q.contains("good night") ->
                "ठीक है! जब भी जरूरत हो, NIGHT को बुला लीजिए।"

            else ->
                "मैंने आपकी बात समझने की कोशिश की है, लेकिन इसका सही जवाब अभी मेरी Offline Knowledge में उपलब्ध नहीं है। Local AI Model जुड़ने के बाद अधिक सवालों के जवाब देने की क्षमता बढ़ाई जा सकेगी।"
        }

        saveMessage("user", input)
        saveMessage("assistant", answer)

        return answer
    }

    // PERSONAL MEMORY
    private fun saveFact(value: String) {
        val facts = getFacts().toMutableList()
        facts.add(value)

        val updated = JSONArray()
        facts.distinct().takeLast(500).forEach {
            updated.put(it)
        }

        prefs.edit()
            .putString("personal_facts", updated.toString())
            .apply()
    }

    private fun getFacts(): List<String> {
        return try {
            val array = JSONArray(
                prefs.getString("personal_facts", "[]")
            )

            (0 until array.length()).mapNotNull {
                array.optString(it).takeIf { value -> value.isNotBlank() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // CHAT HISTORY
    private fun saveMessage(role: String, text: String) {
        history.put(
            JSONObject()
                .put("role", role)
                .put("text", text)
                .put("time", System.currentTimeMillis())
        )

        while (history.length() > 100) {
            history.remove(0)
        }

        prefs.edit()
            .putString("chat_history", history.toString())
            .apply()
    }

    @Synchronized
    fun getHistory(): List<Pair<String, String>> {
        return (0 until history.length()).mapNotNull {
            val item = history.optJSONObject(it)
                ?: return@mapNotNull null

            item.optString("role") to item.optString("text")
        }
    }

    @Synchronized
    fun clearHistory() {
        while (history.length() > 0) {
            history.remove(0)
        }

        prefs.edit()
            .remove("chat_history")
            .apply()
    }

    // MATHEMATICS
    private fun isMathQuestion(q: String): Boolean {
        return Regex("""^[\d\s+\-*/().]+$""").matches(q)
    }

    private fun calculate(q: String): String {
        return try {
            val parts = Regex(
                """^\s*(-?\d+(?:\.\d+)?)\s*([+\-*/])\s*(-?\d+(?:\.\d+)?)\s*$"""
            ).matchEntire(q)
                ?: return "कृपया गणित का सवाल इस तरह पूछें: 25 + 15"

            val a = parts.groupValues[1].toDouble()
            val op = parts.groupValues[2]
            val b = parts.groupValues[3].toDouble()

            val result = when (op) {
                "+" -> a + b
                "-" -> a - b
                "*" -> a * b
                "/" -> {
                    if (b == 0.0) {
                        return "शून्य से भाग नहीं किया जा सकता।"
                    }
                    a / b
                }
                else -> return "यह गणना अभी उपलब्ध नहीं है।"
            }

            "इसका उत्तर है: $result"
        } catch (_: Exception) {
            "गणना नहीं हो पाई।"
        }
    }

    // HINDI NUMBER SUPPORT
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
