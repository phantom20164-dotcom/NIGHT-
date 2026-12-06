package com.nightai.app

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
 * Har dikkat "बातचीत" screen mein likhi jaati hai.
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
    private var offlineBroken = false
    private var errorStreak = 0
    private var micBusyStreak = 0
    private var lastToast = 0L
    private var lastSys = ""
    private val api = NightApi(context)
    private val serverHistory = mutableListOf<Pair<String, String>>()

    private val speakGuard = Runnable {
        sys("आवाज़ खत्म होने का संकेत नहीं मिला, फिर से सुन रहा हूँ")
        speaking = false
        listenLater(200)
    }

    private val phone = NightPhoneActions(context)

    // ---------------- start / stop ----------------

    fun start() {
        if (running) return
        running = true
        NightData.init(context)
        sys("शुरू हो रहा है")
        main.post { createTts("com.google.android.tts") }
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

    private fun createTts(engine: String?) {
        val cb = TextToSpeech.OnInitListener { status ->
            if (!running) return@OnInitListener
            if (status == TextToSpeech.SUCCESS) {
                setupTts()
                sys("आवाज़ इंजन चालू")
                greet()
            } else if (engine != null) {
                tts?.shutdown()
                tts = null
                createTts(null)
            } else {
                sys("आवाज़ इंजन शुरू नहीं हुआ")
                toast("आवाज़ इंजन शुरू नहीं हुआ। फोन की Text-to-speech सेटिंग जाँचो।")
                listen()
            }
        }
        tts = if (engine != null) {
            TextToSpeech(context.applicationContext, cb, engine)
        } else {
            TextToSpeech(context.applicationContext, cb)
        }
    }

    private fun greet() {
        val girl = NightData.getFact("voice") == "girl"
        speak(if (girl) "नमस्ते, मैं सुन रही हूँ।" else "नमस्ते, मैं सुन रहा हूँ।")
    }

    private fun sys(msg: String) {
        if (msg == lastSys) return
        lastSys = msg
        NightData.addLog("s", msg)
    }

    private fun toast(msg: String) {
        val now = System.currentTimeMillis()
        if (now - lastToast < 8000) return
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
            try {
                val v = t.voices?.firstOrNull { it.locale.language == "hi" }
                if (v != null) {
                    t.setVoice(v)
                    hindi = true
                }
            } catch (e: Exception) { }
        }
        if (!hindi) {
            val r2 = t.setLanguage(Locale("en", "IN"))
            if (r2 == TextToSpeech.LANG_MISSING_DATA || r2 == TextToSpeech.LANG_NOT_SUPPORTED) {
                t.setLanguage(Locale.ENGLISH)
            }
            sys("हिंदी आवाज़ नहीं मिली। Google Text-to-speech में हिंदी डाउनलोड करो")
            toast("फोन में हिंदी आवाज़ नहीं है। Google Text-to-speech में हिंदी डाउनलोड करो।")
        }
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
                    sys("बोलने में दिक्कत आई")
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

    private fun errName(e: Int): String = when (e) {
        1 -> "नेटवर्क टाइमआउट"
        2 -> "नेटवर्क"
        3 -> "माइक किसी और ऐप के पास है"
        4 -> "सर्वर"
        5 -> "क्लाइंट"
        8 -> "सुनने वाली सेवा व्यस्त"
        9 -> "अनुमति नहीं"
        12 -> "भाषा समर्थित नहीं"
        13 -> "भाषा उपलब्ध नहीं"
        else -> "कोड $e"
    }

    private fun listen() {
        if (!running || speaking) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            sys("फोन में Google की आवाज़ पहचान सेवा नहीं मिली")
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
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline && !offlineBroken)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            sys("सुनना शुरू नहीं हो पाया, फिर कोशिश")
            recognizer?.destroy()
            recognizer = null
            listenLater(800)
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            micBusyStreak = 0
        }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onResults(results: Bundle?) {
            errorStreak = 0
            micBusyStreak = 0
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
            if (text.isNullOrBlank()) listenLater(300) else handle(text)
        }

        override fun onError(error: Int) {
            if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                sys("सुनने में दिक्कत: ${errName(error)}")
            }
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    toast("माइक की अनुमति दो, तभी मैं सुन पाऊँगा।")
                    running = false
                }
                12, 13 -> {
                    offlineBroken = true
                    preferOffline = false
                    toast("ऑफलाइन हिंदी पैक नहीं मिला। अभी इंटरनेट से सुन रहा हूँ।")
                    recognizer?.destroy()
                    recognizer = null
                    listenLater(400)
                }
                SpeechRecognizer.ERROR_AUDIO,
                SpeechRecognizer.ERROR_CLIENT,
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    micBusyStreak++
                    recognizer?.runCatching {
                        cancel()
                        destroy()
                    }
                    recognizer = null
                    if (micBusyStreak == 2 || micBusyStreak % 6 == 0) {
                        toast("माइक Gboard या किसी वॉइस-टाइपिंग के पास है। Gboard बंद (Force stop) करो, मैं अपने आप दोबारा सुनने लगूँगा।")
                    }
                    listenLater((1500L * micBusyStreak).coerceAtMost(8000L))
                }
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> {
                    if (offlineBroken) {
                        listenLater(3000)
                    } else {
                        if (preferOffline) {
                            errorStreak++
                            if (errorStreak >= 2) { preferOffline = false; errorStreak = 0 }
                        } else {
                            preferOffline = true
                        }
                        listenLater(800)
                    }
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
        main.postDelayed(speakGuard, 4000L + text.length * 130L)
        val ok = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "night")
        if (ok != TextToSpeech.SUCCESS) {
            main.removeCallbacks(speakGuard)
            speaking = false
            sys("बोलने का आदेश नहीं चला")
            listenLater(500)
        }
    }

    // ---------------- samajhna ----------------

    private fun handle(raw: String) {
        onHeard(raw)
        NightData.addLog("u", raw)
        val t = NightData.norm(raw)

        if (NightData.has(t, "सुनना बंद", "सुनना बन्द", "stop listening")) {
            speak("ठीक है, सुनना बंद कर रहा हूँ।")
            running = false
            main.postDelayed({ NightVoiceService.stop(context) }, 2500)
            return
        }

        if (mind.hasPending()) {
            speak(mind.consumePending(raw))
            return
        }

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
            speak(phone.openApp(learnedAction))
            return
        }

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

        if (NightData.has(t, "कॉल", "फोन लगा", "call")) {
            speak(phone.doCall(t))
            return
        }

        if (phone.openWords.any { NightData.has(t, it) }) {
            speak(phone.openApp(t))
            return
        }

        if (onUnknown?.invoke(raw) == true) return
        if (Config.isReady(context)) {
            askServer(raw, t)
            return
        }
        speak(mind.talk(t))
    }

    // ---------------- server se poochna ----------------

    private fun askServer(raw: String, t: String) {
        speaking = true
        recognizer?.cancel()
        main.removeCallbacks(speakGuard)
        Thread {
            val result = try {
                kotlinx.coroutines.runBlocking {
                    api.chat(raw, serverHistory.toList())
                }
            } catch (e: Exception) {
                null
            }
            main.post {
                if (!running) return@post
                if (result == null) {
                    sys("सर्वर नहीं मिला, ऑफलाइन जवाब दे रही हूँ")
                    speak(mind.talk(t))
                } else {
                    serverHistory.add("user" to raw)
                    serverHistory.add("assistant" to result.reply)
                    while (serverHistory.size > 24) serverHistory.removeAt(0)
                    if (result.actions.isNotEmpty()) {
                        sys("${result.actions.size} काम पुष्टि के लिए रुके हैं")
                    }
                    speak(result.reply)
                }
            }
        }.start()
    }
}
