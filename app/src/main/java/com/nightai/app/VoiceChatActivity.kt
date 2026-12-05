package com.nightai.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

class VoiceChatActivity : Activity(), TextToSpeech.OnInitListener {

    private val ui = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var handsFree = false
    private var resumed = false
    private var errorCount = 0
    private var uid = 0

    private lateinit var logView: TextView
    private lateinit var scroll: ScrollView
    private lateinit var status: TextView
    private lateinit var micBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0F1A"))
            setPadding(32, 64, 32, 32)
        }
        status = TextView(this).apply {
            text = "माइक दबाइए और बोलिए"
            setTextColor(Color.parseColor("#8FA3C7"))
            textSize = 15f
        }
        logView = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 17f
            setPadding(0, 24, 0, 24)
        }
        scroll = ScrollView(this).apply { addView(logView) }
        micBtn = Button(this).apply {
            text = "🎤  शुरू करें"
            textSize = 20f
            setOnClickListener { toggle() }
        }
        root.addView(status)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(micBtn, LinearLayout.LayoutParams(-1, 180).apply { gravity = Gravity.BOTTOM })
        setContentView(root)

        tts = TextToSpeech(this, this)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 11)
        }
    }

    override fun onInit(s: Int) {
        if (s != TextToSpeech.SUCCESS) { setStatus("बोलने वाला इंजन शुरू नहीं हुआ"); return }
        val t = tts ?: return
        var r = t.setLanguage(Locale("hi", "IN"))
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            t.setLanguage(Locale.getDefault())
        }
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onError(id: String?) { ui.post { afterSpeak() } }
            override fun onDone(id: String?) { ui.post { afterSpeak() } }
        })
        ttsReady = true
    }

    private fun afterSpeak() {
        if (handsFree && resumed) ui.postDelayed({ startListening() }, 700)
    }

    private fun toggle() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 11); return
        }
        handsFree = !handsFree
        if (handsFree) {
            errorCount = 0
            micBtn.text = "⏹  रोकें"
            startListening()
        } else {
            micBtn.text = "🎤  शुरू करें"
            stopAll()
            setStatus("रुका हुआ है")
        }
    }

    private fun newRecognizer(): SpeechRecognizer? {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            setStatus("फ़ोन में Google ऐप या Speech Services चालू करें")
            handsFree = false
            micBtn.text = "🎤  शुरू करें"
            return null
        }
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        r.setRecognitionListener(listener)
        recognizer = r
        return r
    }

    private fun startListening() {
        if (!handsFree || !resumed) return
        val r = recognizer ?: newRecognizer() ?: return
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        }
        try { r.startListening(i); setStatus("सुन रहा हूँ…") }
        catch (e: Exception) { recognizer = null; ui.postDelayed({ startListening() }, 1000) }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(p: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(v: Float) {}
        override fun onBufferReceived(b: ByteArray?) {}
        override fun onEndOfSpeech() { setStatus("समझ रहा हूँ…") }
        override fun onPartialResults(p: Bundle?) {}
        override fun onEvent(t: Int, p: Bundle?) {}

        override fun onResults(res: Bundle?) {
            val text = res?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (text.isNullOrBlank()) { retry(); return }
            errorCount = 0
            handle(text)
        }

        override fun onError(code: Int) {
            when (code) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    handsFree = false; micBtn.text = "🎤  शुरू करें"
                    setStatus("माइक की अनुमति दीजिए")
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> { recognizer = null; retry(1200) }
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> retry(800)
                else -> { recognizer = null; retry(1500) }
            }
        }
    }

    private fun retry(delay: Long = 800) {
        errorCount++
        if (errorCount > 6) {
            handsFree = false
            micBtn.text = "🎤  शुरू करें"
            setStatus("आवाज़ नहीं आई। माइक दबाकर फिर शुरू करें")
            return
        }
        if (handsFree && resumed) ui.postDelayed({ startListening() }, delay)
    }

    private fun handle(text: String) {
        addLine("आप: $text")
        when (val r = CommandRouter.route(text)) {
            is Route.Local -> {
                // WhatsApp पढ़ने के लिए यहाँ बाद में Accessibility वाला कोड जुड़ेगा
                val reply = LocalExecutor.run(this, r.action) { null }
                speak(reply)
            }
            is Route.Server -> {
                setStatus("जवाब सोच रहा हूँ…")
                Thread {
                    val ans = askServer(r.text)
                    ui.post {
                        speak(ans ?: "इस सवाल के लिए सर्वर चाहिए, अभी कनेक्ट नहीं है")
                    }
                }.start()
            }
        }
    }

    /** यहाँ आपके सर्वर का कॉल जुड़ेगा। अभी null लौटता है। */
    private fun askServer(q: String): String? {
        return null
    }

    private fun speak(text: String) {
        addLine("NIGHT: $text")
        recognizer?.cancel()
        if (!ttsReady) { afterSpeak(); return }
        setStatus("बोल रहा हूँ…")
        uid++
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "u$uid")
    }

    private fun addLine(s: String) {
        logView.append(s + "\n\n")
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun setStatus(s: String) { status.text = s }

    private fun stopAll() {
        ui.removeCallbacksAndMessages(null)
        recognizer?.cancel()
        tts?.stop()
    }

    override fun onResume() { super.onResume(); resumed = true; if (handsFree) startListening() }
    override fun onPause() { super.onPause(); resumed = false; recognizer?.cancel() }

    override fun onDestroy() {
        super.onDestroy()
        ui.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        tts?.shutdown()
    }

    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, g: IntArray) {
        super.onRequestPermissionsResult(rc, p, g)
        if (g.isNotEmpty() && g[0] == PackageManager.PERMISSION_GRANTED) setStatus("अब माइक दबाइए")
        else setStatus("माइक की अनुमति के बिना सुन नहीं पाऊँगा")
    }
}
