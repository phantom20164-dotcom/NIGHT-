package com.nightai.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NightVoiceService : Service() {

    companion object {
        const val ACTION_START = "com.nightai.app.ACTION_START"
        const val ACTION_STOP = "com.nightai.app.ACTION_STOP"
        const val ACTION_PAUSE = "com.nightai.app.ACTION_PAUSE"
        const val ACTION_RESUME = "com.nightai.app.ACTION_RESUME"

        private const val CHANNEL_ID = "night_voice_channel"
        private const val NOTIF_ID = 1101

        // MainActivity इसी state को देखकर circle घुमाता है
        private val _state = MutableStateFlow(false)
        val state: StateFlow<Boolean> = _state.asStateFlow()

        @Volatile
        var isRunning: Boolean = false
            private set

        private fun setRunning(value: Boolean) {
            isRunning = value
            _state.value = value
        }

        fun start(context: Context) {
            val i = Intent(context, NightVoiceService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, i)
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, NightVoiceService::class.java).setAction(ACTION_STOP)
            )
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var paused = false
    private var speaking = false
    private var listening = false
    private var destroyed = false

    // ---------------------------------------------------------------
    // Service lifecycle
    // ---------------------------------------------------------------

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        setRunning(true)
        destroyed = false
        createChannel()
        initTts()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        showForeground("NIGHT सुन रहा है")

        when (intent?.action) {
            ACTION_STOP -> {
                stopVoiceService()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> pauseVoice()
            ACTION_RESUME -> resumeVoice()
            else -> startListeningSafe()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        destroyed = true
        setRunning(false)
        mainHandler.removeCallbacksAndMessages(null)
        releaseRecognizer()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        super.onDestroy()
    }

    // ---------------------------------------------------------------
    // Foreground notification
    // ---------------------------------------------------------------

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "NIGHT Voice",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pi = if (openIntent != null) {
            PendingIntent.getActivity(
                this, 0, openIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        } else null

        val stopPi = PendingIntent.getService(
            this, 1,
            Intent(this, NightVoiceService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("NIGHT AI")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setContentIntent(pi)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "बंद करें", stopPi)
            .build()
    }

    private fun showForeground(text: String) {
        val n = buildNotification(text)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIF_ID, n)
            }
        } catch (e: Exception) {
            // अगर permission की दिक्कत हो तो crash की जगह service बंद कर दो
            stopSelf()
        }
    }

    // ---------------------------------------------------------------
    // Public controls
    // ---------------------------------------------------------------

    fun stopVoiceService() {
        paused = true
        mainHandler.removeCallbacksAndMessages(null)
        releaseRecognizer()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        stopForeground(true)
        stopSelf()
    }

    fun pauseVoice() {
        paused = true
        mainHandler.removeCallbacksAndMessages(null)
        releaseRecognizer()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        showForeground("NIGHT रुका हुआ है")
    }

    fun resumeVoice() {
        paused = false
        showForeground("NIGHT सुन रहा है")
        startListeningSafe()
    }

    // ---------------------------------------------------------------
    // Text to speech (बोलना)
    // ---------------------------------------------------------------

    private fun initTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val t = tts
                if (t != null) {
                    var r = t.setLanguage(Locale("hi", "IN"))
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                        r = t.setLanguage(Locale.getDefault())
                    }
                    t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            speaking = true
                        }

                        override fun onDone(utteranceId: String?) {
                            speaking = false
                            mainHandler.post { afterSpeaking() }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            speaking = false
                            mainHandler.post { afterSpeaking() }
                        }
                    })
                    ttsReady = true
                }
            }
        }
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        val t = tts
        if (t == null || !ttsReady) {
            // आवाज़ तैयार नहीं, तो सुनना जारी रखो
            mainHandler.postDelayed({ startListeningSafe() }, 800)
            return
        }
        // बोलते समय खुद की आवाज़ न सुने
        releaseRecognizer()
        speaking = true
        val params = Bundle()
        t.speak(text, TextToSpeech.QUEUE_FLUSH, params, "night_utt_" + System.currentTimeMillis())
    }

    private fun afterSpeaking() {
        if (destroyed || paused) return
        // थोड़ा रुककर फिर सुनो, ताकि बार-बार beep न आए
        mainHandler.postDelayed({ startListeningSafe() }, 600)
    }

    // ---------------------------------------------------------------
    // Speech recognition (सुनना)
    // ---------------------------------------------------------------

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun isOnline(): Boolean {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            false
        }
    }

    private fun startListeningSafe() {
        if (destroyed || paused || speaking || listening) return
        if (!hasMicPermission()) {
            speak("माइक की अनुमति दीजिए")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            return
        }

        releaseRecognizer()

        try {
            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            sr.setRecognitionListener(listener)
            recognizer = sr

            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            i.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            // इंटरनेट न हो तो फ़ोन के अंदर वाली पहचान इस्तेमाल करो
            i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, !isOnline())

            listening = true
            sr.startListening(i)
        } catch (e: Exception) {
            listening = false
            scheduleRestart(1500)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (destroyed || paused) return
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({ startListeningSafe() }, delayMs)
    }

    private fun releaseRecognizer() {
        listening = false
        try {
            recognizer?.cancel()
        } catch (_: Exception) {
        }
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onError(error: Int) {
            listening = false
            if (destroyed || paused || speaking) return
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    speak("माइक की अनुमति दीजिए")
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    releaseRecognizer()
                    scheduleRestart(1500)
                }
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    // चुप्पी: ज़्यादा देर रुककर दोबारा, ताकि beep न बजे
                    releaseRecognizer()
                    scheduleRestart(1200)
                }
                else -> {
                    releaseRecognizer()
                    scheduleRestart(2000)
                }
            }
        }

        override fun onResults(results: Bundle?) {
            listening = false
            val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val heard = list?.firstOrNull()?.trim().orEmpty()
            releaseRecognizer()
            if (heard.isEmpty()) {
                scheduleRestart(800)
                return
            }
            handleCommand(heard)
        }
    }

    // ---------------------------------------------------------------
    // जवाब देना: online और offline दोनों
    // ---------------------------------------------------------------

    private fun handleCommand(text: String) {
        val lower = text.lowercase(Locale.getDefault())

        // रुकने/बंद करने के आदेश
        if (lower.contains("बंद करो") || lower.contains("band karo") || lower.contains("stop")) {
            speak("ठीक है, बंद कर रहा हूँ")
            mainHandler.postDelayed({ stopVoiceService() }, 2500)
            return
        }

        if (isOnline()) {
            // यहाँ आप अपना online AI/API लगा सकते हैं।
            val online = onlineReply(text)
            speak(online ?: offlineReply(lower, text))
        } else {
            speak(offlineReply(lower, text))
        }
    }

    // इंटरनेट वाला जवाब। null लौटाने पर अपने आप offline जवाब चलेगा।
    private fun onlineReply(text: String): String? {
        return null
    }

    private fun offlineReply(lower: String, original: String): String {
        return when {
            lower.contains("समय") || lower.contains("टाइम") || lower.contains("time") -> {
                val t = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                "अभी समय है $t"
            }
            lower.contains("तारीख") || lower.contains("date") || lower.contains("आज") -> {
                val d = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())
                "आज की तारीख है $d"
            }
            lower.contains("नमस्ते") || lower.contains("हेलो") || lower.contains("hello") -> {
                "नमस्ते, मैं नाइट हूँ। बताइए क्या मदद करूँ?"
            }
            lower.contains("कैसे हो") || lower.contains("kaise ho") -> {
                "मैं बिल्कुल ठीक हूँ, आप बताइए"
            }
            else -> "आपने कहा: $original"
        }
    }
}
