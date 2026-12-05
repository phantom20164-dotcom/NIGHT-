package com.nightai.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import java.util.Calendar
import java.util.Locale

/**
 * Sunta hai, samajhta hai, bolkar jawab deta hai, seekhta hai.
 * Offline pack na mile to apne aap internet wale sunne par chala jaata hai.
 */
class OfflineVoiceEngine(
    private val context: Context,
    private val onReply: (String) -> Unit,
    private val onHeard: (String) -> Unit = {},
    private val onUnknown: ((String) -> Boolean)? = null
) {

    private val main = Handler(Looper.getMainLooper())
    private val mind = NightMind()

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var running = false
    private var speaking = false
    private var preferOffline = true
    private var errorStreak = 0
    private var lastToast = 0L

    private val speakGuard = Runnable {
        speaking = false
        listenLater(200)
    }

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

    private val contactAliases = mapOf(
        "मम्मी" to listOf("mummy", "mom", "maa", "mother", "mama"),
        "माँ" to listOf("mummy", "mom", "maa", "mother"),
        "मां" to listOf("mummy", "mom", "maa", "mother"),
        "पापा" to listOf("papa", "dad", "father", "pappa"),
        "भाई" to listOf("bhai", "brother", "bro"),
        "दीदी" to listOf("didi", "sister", "sis"),
        "बहन" to listOf("behen", "bahan", "sister", "sis")
    )

    // ---------------- start / stop ----------------

    fun start() {
        if (running) return
        running = true
        NightData.init(context)
        main.post {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    setupTts()
                } else {
                    toast("आवाज़ इंजन शुरू नहीं हुआ। फोन की Text-to-speech सेटिंग जाँचो।")
                }
                listen()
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

    private fun toast(msg: String) {
        val now = System.currentTimeMillis()
        if (now - lastToast < 20000) return
        lastToast = now
        main.post { Toast.makeText(context.applicationContext, msg, Toast.LENGTH_LONG).show() }
    }

    private fun setupTts() {
        val t = tts ?: return
        var hindi = false
        val r = t.setLanguage(Locale("hi", "IN"))
        if (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED) {
            hindi = true
        } else {
            val r2 = t.setLanguage(Locale("en", "IN"))
            if (r2 == TextToSpeech.LANG_MISSING_DATA || r2 == TextToSpeech.LANG_NOT_SUPPORTED) {
                t.setLanguage(Locale.ENGLISH)
            }
        }
        if (!hindi) toast("फोन में हिंदी आवाज़ नहीं है। Google Text-to-speech में हिंदी डाउनलोड करो।")
        applyVoice()
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                main.post {
                    main.removeCallbacks(speakGuard)
                    speaking = false
                    listenLater(300)
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                main.post {
                    main.removeCallbacks(speakGuard)
                    speaking = false
                    listenLater(300)
                }
            }
        })
    }

    private fun applyVoice() {
        val girl = NightData.getFact("voice") == "girl"
        mind.girl = girl
        val t = tts ?: return
        if (girl) { t.setPitch(1.5f); t.setSpeechRate(1.0f) }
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
            toast("इस फोन में आवाज़ पहचानने वाली सेवा (Google) नहीं मिली।")
            return
        }
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer?.setRecognitionListener(listener)
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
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
            errorStreak = 0
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
            if (text.isNullOrBlank()) listenLater(300) else handle(text)
        }

        override fun onError(error: Int) {
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    toast("माइक की अनुमति दो, तभी मैं सुन पाऊँगा।")
                    running = false
                }
                12, 13 -> {
                    if (preferOffline) {
                        preferOffline = false
                        toast("ऑफलाइन हिंदी पैक नहीं मिला। Settings > Google > Voice > Offline speech में हिंदी डाउनलोड करो। अभी इंटरनेट से सुन रहा हूँ।")
                    }
                    recognizer?.destroy()
                    recognizer = null
                    listenLater(400)
                }
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> {
                    if (preferOffline) {
                        errorStreak++
                        if (errorStreak >= 2) {
                            preferOffline = false
                            errorStreak = 0
                            toast("ऑफलाइन पैक नहीं चल रहा। हिंदी ऑफलाइन पैक डाउनलोड करो।")
                        }
                        listenLater(500)
                    } else {
                        preferOffline = true
                        listenLater(3000)
                    }
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    recognizer?.destroy()
                    recognizer = null
                    listenLater(700)
                }
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> listenLater(200)
                else -> listenLater(500)
            }
        }
    }

    // ---------------- bolna ----------------

    private fun speak(text: String) {
        NightData.addLog("n", text)
        onReply(text)
        applyVoice()
        speaking = true
        recognizer?.cancel()
        main.removeCallbacks(speakGuard)
        main.postDelayed(speakGuard, 20000)
        val ok = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "night")
        if (ok != TextToSpeech.SUCCESS) {
            main.removeCallbacks(speakGuard)
            speaking = false
            listenLater(500)
        }
    }

    // ---------------- samajhna ----------------

    private fun handle(raw: String) {
        onHeard(raw)
        NightData.addLog("u", raw)
        val t = NightData.norm(raw)

        // sunna band
        if (NightData.has(t, "सुनना बंद", "सुनना बन्द", "stop listening")) {
            speak("ठीक है, सुनना बंद कर रहा हूँ।")
            running = false
            main.postDelayed({ NightVoiceService.stop(context) }, 2500)
            return
        }

        // pichhla sawal "kya jawab dun?" tha to ye uska jawab hai
        if (mind.hasPending()) {
            speak(mind.consumePending(raw))
            return
        }

        // awaaz badlo
        if (NightData.has(t, "लड़की की आवाज", "लड़की वाली आवाज", "girl voice")) {
            NightData.setFact("voice", "girl")
            applyVoice()
            speak("ठीक है, अब मैं लड़की की आवाज़ में बात करूँगी।")
            return
        }
        if (NightData.has(t, "लड़के की आवाज", "लड़के वाली आवाज", "boy voice")) {
            NightData.setFact("voice", "boy")
            applyVoice()
            speak("ठीक है, अब मैं लड़के की आवाज़ में बात करूँगा।")
            return
        }

        // seekho: "सीखो <baat> मतलब <app>"
        val learnMatch = Regex("(?:सीखो|सिखो|seekho|seekh|learn) (.+?) (?:मतलब|matlab|means) (.+)").find(t)
        if (learnMatch != null) {
            val phrase = learnMatch.groupValues[1]
            val target = learnMatch.groupValues[2]
            NightData.setAction(phrase, target)
            speak("समझ गया। अब जब तुम \"$phrase\" बोलोगे तो मैं \"$target\" खोलूँगा।")
            return
        }
        val learnedAction = NightData.getAction(t)
        if (learnedAction != null) {
            speak(openApp(learnedAction))
            return
        }

        // samay aur tareekh
        if (NightData.has(t, "कितने बजे", "टाइम क्या", "समय क्या", "what time", "time kya")) {
            val c = Calendar.getInstance()
            var h = c.get(Calendar.HOUR)
            if (h == 0) h = 12
            speak("अभी $h बजकर ${c.get(Calendar.MINUTE)} मिनट हुए हैं।")
            return
        }
        if (NightData.has(t, "आज की तारीख", "तारीख क्या", "आज कौन सा दिन", "today date")) {
            val c = Calendar.getInstance()
            speak("आज ${c.get(Calendar.DAY_OF_MONTH)} तारीख है, महीना ${c.get(Calendar.MONTH) + 1}, साल ${c.get(Calendar.YEAR)}।")
            return
        }

        // volume
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (NightData.has(t, "आवाज़ बढ़ा", "वॉल्यूम बढ़ा", "volume badha", "volume up")) {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            speak("आवाज़ बढ़ा दी।")
            return
        }
        if (NightData.has(t, "आवाज़ कम", "वॉल्यूम कम", "volume kam", "volume down")) {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            speak("आवाज़ कम कर दी।")
            return
        }

        // call
        if (NightData.has(t, "कॉल", "फोन लगा", "call")) {
            speak(doCall(t))
            return
        }

        // app kholo
        if (openWords.any { NightData.has(t, it) }) {
            speak(openApp(t))
            return
        }

        // baatcheet
        if (onUnknown?.invoke(raw) == true) return
        speak(mind.talk(t))
    }

    // ---------------- call ----------------

    private fun toAsciiDigits(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            if (ch in '०'..'९') sb.append(('0'.code + (ch - '०')).toChar()) else sb.append(ch)
        }
        return sb.toString()
    }

    private fun hasPerm(p: String): Boolean =
        context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun doCall(t: String): String {
        val digits = toAsciiDigits(t).filter { it.isDigit() }
        var number: String? = if (digits.length >= 7) digits else null

        if (number == null) {
            val m = Regex("(.+?) को (?:कॉल|फोन|call)").find(t)
                ?: Regex("(?:कॉल|call|फोन) (.+)").find(t)
            val stop = setOf("करो", "लगाओ", "मुझे", "please", "plz", "एक", "कर", "दो", "लगा")
            val name = (m?.groupValues?.get(1) ?: "")
                .split(" ")
                .filter { it.isNotBlank() && it !in stop }
                .joinToString(" ")
            if (name.isBlank()) return "किसे कॉल करूँ? नाम या नंबर बोलो।"
            if (!hasPerm(Manifest.permission.READ_CONTACTS)) return "संपर्क देखने की अनुमति दो, फिर कॉल लगाऊँगा।"
            number = findContact(name)
            if (number == null) return "संपर्क में \"$name\" नहीं मिला।"
        }

        val canCall = hasPerm(Manifest.permission.CALL_PHONE)
        return try {
            val i = Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:$number"))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
            if (canCall) "कॉल लगा रहा हूँ।" else "नंबर डायल स्क्रीन पर खोल दिया है।"
        } catch (e: Exception) {
            "कॉल नहीं लग पाई।"
        }
    }

    private fun findContact(name: String): String? {
        val cands = ArrayList<String>()
        cands.add(name)
        for ((k, v) in contactAliases) {
            if (name.contains(NightData.norm(k))) cands.addAll(v)
        }
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null, null, null
        ) ?: return null
        cursor.use {
            while (it.moveToNext()) {
                val n = NightData.norm(it.getString(0) ?: "")
                if (cands.any { k -> n.contains(NightData.norm(k)) }) return it.getString(1)
            }
        }
        return null
    }

    // ---------------- app kholna ----------------

    private fun openApp(spoken: String): String {
        var name = NightData.norm(spoken)
        for (w in openWords) name = name.replace(NightData.norm(w), " ")
        name = name.trim()
        if (name.isBlank()) return "कौन सा ऐप खोलूँ?"

        var key = name
        for ((hi, en) in aliases) {
            if (name.contains(NightData.norm(hi))) { key = en; break }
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
