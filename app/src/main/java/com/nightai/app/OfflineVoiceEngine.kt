package com.nightai.app

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Calendar
import java.util.Locale

/**
 * Offline voice engine: sunta hai, samajhta hai, bolkar jawab deta hai, aur seekhta rehta hai.
 * Main thread par start() aur stop() chalao.
 *
 * onReply   -> jawab ka text, screen par dikhane ke liye
 * onHeard   -> jo tumne bola, screen par dikhane ke liye
 * onUnknown -> agar command samajh na aaye to apna online dimaag yahan jodo (true lautao to maana jaayega sambhal liya)
 */
class OfflineVoiceEngine(
    private val context: Context,
    private val onReply: (String) -> Unit,
    private val onHeard: (String) -> Unit = {},
    private val onUnknown: ((String) -> Boolean)? = null
) {

    private val main = Handler(Looper.getMainLooper())
    private val memory = OfflineMemoryStore(context)

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var running = false
    private var speaking = false
    private var girlVoice = false

    private val openWords = listOf("खोलो", "खोल", "ओपन", "चालू करो", "चलाओ", "open", "kholo", "khol")

    private val aliases = mapOf(
        "यूट्यूब" to "youtube", "यू ट्यूब" to "youtube",
        "व्हाट्सएप" to "whatsapp", "व्हाट्सऐप" to "whatsapp", "वॉट्सऐप" to "whatsapp", "वाट्सएप" to "whatsapp",
        "इंस्टाग्राम" to "instagram", "इंस्टा" to "instagram",
        "कैमरा" to "camera", "गैलरी" to "gallery", "फोटो" to "photos",
        "सेटिंग" to "settings", "सेटिंग्स" to "settings",
        "क्रोम" to "chrome", "गूगल" to "google", "मैप्स" to "maps", "मैप" to "maps",
        "फोन" to "phone", "कैलकुलेटर" to "calculator", "घड़ी" to "clock",
        "स्पॉटिफाई" to "spotify", "टेलीग्राम" to "telegram", "फेसबुक" to "facebook"
    )

    // ---------------- start / stop ----------------

    fun start() {
        if (running) return
        running = true
        main.post {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    setupTts()
                    listen()
                } else {
                    onReply("आवाज़ इंजन शुरू नहीं हुआ। फोन की Text-to-speech सेटिंग जाँचो।")
                }
            }
        }
    }

    fun stop() {
        running = false
        main.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    private fun setupTts() {
        val t = tts ?: return
        val r = t.setLanguage(Locale("hi", "IN"))
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            t.setLanguage(Locale.ENGLISH)
        }
        applyVoice()
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                main.post { speaking = false; listenLater(300) }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                main.post { speaking = false; listenLater(300) }
            }
        })
    }

    private fun applyVoice() {
        val t = tts ?: return
        if (girlVoice) { t.setPitch(1.5f); t.setSpeechRate(1.0f) }
        else { t.setPitch(1.15f); t.setSpeechRate(1.05f) }
    }

    // ---------------- sunna ----------------

    private fun listenLater(delayMs: Long) {
        if (!running) return
        main.postDelayed({ listen() }, delayMs)
    }

    private fun listen() {
        if (!running || speaking) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onReply("इस फोन में आवाज़ पहचानने वाली सेवा नहीं मिली।")
            return
        }
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer?.setRecognitionListener(listener)
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            recognizer?.destroy()
            recognizer = null
            listenLater(800)
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onResults(results: Bundle?) {
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
            if (text.isNullOrBlank()) listenLater(300) else handle(text)
        }

        override fun onError(error: Int) {
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    onReply("माइक की अनुमति दो, तभी मैं सुन पाऊँगा।")
                    running = false
                }
                12, 13 -> {
                    onReply("ऑफलाइन हिंदी पैक डाउनलोड करो: Settings > Google > Voice > Offline speech recognition।")
                    running = false
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    recognizer?.destroy()
                    recognizer = null
                    listenLater(700)
                }
                else -> listenLater(400)
            }
        }
    }

    // ---------------- bolna ----------------

    private fun speak(text: String) {
        onReply(text)
        speaking = true
        recognizer?.cancel()
        val ok = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "night")
        if (ok != TextToSpeech.SUCCESS) {
            speaking = false
            listenLater(500)
        }
    }

    // ---------------- samajhna ----------------

    private fun handle(raw: String) {
        onHeard(raw)
        val t = raw.lowercase().trim()

        // 1) sunna band
        if (t.contains("सुनना बंद") || t.contains("stop listening")) {
            speak("ठीक है, सुनना बंद कर रहा हूँ।")
            running = false
            return
        }

        // 2) awaaz badlo
        if (t.contains("लड़की की आवाज") || t.contains("girl voice") || t.contains("लड़की वाली आवाज")) {
            girlVoice = true; applyVoice()
            speak("ठीक है, अब मैं लड़की की आवाज़ में बात करूँगी।")
            return
        }
        if (t.contains("लड़के की आवाज") || t.contains("boy voice") || t.contains("लड़के वाली आवाज")) {
            girlVoice = false; applyVoice()
            speak("ठीक है, अब मैं लड़के की आवाज़ में बात करूँगा।")
            return
        }

        // 3) seekho: "सीखो <baat> मतलब <app>"
        val learnRx = Regex("(?:सीखो|सिखो|seekho|seekh|learn)\\s+(.+?)\\s+(?:मतलब|matlab|means)\\s+(.+)")
        learnRx.find(t)?.let {
            val phrase = it.groupValues[1]
            val target = it.groupValues[2]
            memory.learn(phrase, target)
            speak("समझ गया। अब जब तुम \"$phrase\" बोलोगे तो मैं \"$target\" खोलूँगा।")
            return
        }

        // 4) pehle seekhi hui baat
        memory.recall(t)?.let { target ->
            speak(openApp(target))
            return
        }

        // 5) naam yaad rakhna
        Regex("मेरा नाम (.+) है").find(t)?.let {
            val name = it.groupValues[1].trim()
            memory.remember("user_name", name)
            speak("अच्छा $name, अब मैं तुम्हारा नाम याद रखूँगा।")
            return
        }
        if (t.contains("मेरा नाम क्या")) {
            val n = memory.fact("user_name")
            speak(if (n != null) "तुम्हारा नाम $n है।" else "अभी तुमने अपना नाम बताया ही नहीं।")
            return
        }

        // 6) samay aur tareekh
        if (t.contains("समय") || t.contains("कितने बजे") || t.contains("time")) {
            val c = Calendar.getInstance()
            var h = c.get(Calendar.HOUR)
            if (h == 0) h = 12
            speak("अभी $h बजकर ${c.get(Calendar.MINUTE)} मिनट हुए हैं।")
            return
        }
        if (t.contains("तारीख") || t.contains("आज की date") || t.contains("आज कौन सा दिन")) {
            val c = Calendar.getInstance()
            speak("आज ${c.get(Calendar.DAY_OF_MONTH)} तारीख है, महीना ${c.get(Calendar.MONTH) + 1}, साल ${c.get(Calendar.YEAR)}।")
            return
        }

        // 7) volume
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (t.contains("आवाज़ बढ़ा") || t.contains("आवाज बढ़ा") || t.contains("volume badha") || t.contains("वॉल्यूम बढ़ा")) {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            speak("आवाज़ बढ़ा दी।")
            return
        }
        if (t.contains("आवाज़ कम") || t.contains("आवाज कम") || t.contains("volume kam") || t.contains("वॉल्यूम कम")) {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            speak("आवाज़ कम कर दी।")
            return
        }

        // 8) app kholo
        if (openWords.any { t.contains(it) }) {
            speak(openApp(t))
            return
        }

        // 9) call (dial screen kholta hai)
        if (t.contains("कॉल") || t.contains("फोन लगा") || t.contains("call")) {
            val digits = toAsciiDigits(t).filter { it.isDigit() }
            if (digits.length >= 7) {
                val i = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
                speak("नंबर डायल स्क्रीन पर खोल दिया है।")
            } else {
                speak("किस नंबर पर कॉल करूँ? नंबर बोलकर बताओ।")
            }
            return
        }

        // 10) samajh nahi aaya -> online dimaag ko do
        if (onUnknown?.invoke(raw) == true) return
        speak("यह मुझे अभी नहीं आता। तुम सिखा दो: बोलो \"सीखो ... मतलब ...\"।")
    }

    private fun toAsciiDigits(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            if (ch in '०'..'९') sb.append(('0'.code + (ch - '०')).toChar()) else sb.append(ch)
        }
        return sb.toString()
    }

    private fun openApp(spoken: String): String {
        var name = spoken.lowercase()
        for (w in openWords) name = name.replace(w, " ")
        name = name.trim()
        if (name.isBlank()) return "कौन सा ऐप खोलूँ?"

        var key = name
        for ((hi, en) in aliases) {
            if (name.contains(hi)) { key = en; break }
        }

        val pm = context.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val match = pm.queryIntentActivities(query, 0).firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(key)
        }
        val launch = match?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
        return if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            "ठीक है, खोल रहा हूँ।"
        } else {
            "मुझे \"$name\" नाम का ऐप नहीं मिला।"
        }
    }
}
