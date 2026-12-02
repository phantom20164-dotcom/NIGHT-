
package com.nightai.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

class NightVoiceService : Service() {

    companion object {
        const val ACTION_START = "com.nightai.app.START_VOICE"
        const val ACTION_STOP = "com.nightai.app.STOP_VOICE"

        private const val CHANNEL_ID = "night_voice_channel"
        private const val NOTIFICATION_ID = 301
    }

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var listening = false
    private var speaking = false
    private var active = false

    private val history = mutableListOf<Pair<String, String>>()
    private lateinit var api: NightApi

    override fun onCreate() {
        super.onCreate()
        api = NightApi(applicationContext)
        createNotificationChannel()
        initializeTts()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {
            ACTION_STOP -> {
                stopVoiceService()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                if (!Config.isReady(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(
                            NOTIFICATION_ID,
                            makeNotification("NIGHT चालू है"),
                            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                        )
                    } else {
                        startForeground(
                            NOTIFICATION_ID,
                            makeNotification("NIGHT चालू है")
                        )
                    }

                    active = true
                    startListening()

                } catch (e: Exception) {
                    stopVoiceService()
                }
            }
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NIGHT Voice Assistant",
                NotificationManager.IMPORTANCE_LOW
            )

            channel.description = "Background voice conversation"

            val manager =
                getSystemService(NotificationManager::class.java)

            manager.createNotificationChannel(channel)
        }
    }

    private fun makeNotification(message: String): Notification {
        val stopIntent = Intent(this, NightVoiceService::class.java)
            .setAction(ACTION_STOP)

        val pendingStop = android.app.PendingIntent.getService(
            this,
            302,
            stopIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                android.app.PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("NIGHT AI")
            .setContentText(message)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_media_pause,
                "STOP",
                pendingStop
            )
            .build()
    }

    private fun updateNotification(message: String) {
        val manager =
            getSystemService(NotificationManager::class.java)

        manager.notify(
            NOTIFICATION_ID,
            makeNotification(message)
        )
    }

    private fun initializeTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("hi", "IN")

                tts?.setOnUtteranceProgressListener(
                    object : UtteranceProgressListener() {

                        override fun onStart(utteranceId: String?) {
                            speaking = true
                        }

                        override fun onDone(utteranceId: String?) {
                            speaking = false
                            handler.post {
                                if (active) scheduleListening()
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            speaking = false
                            handler.post {
                                if (active) scheduleListening()
                            }
                        }
                    }
                )

                ttsReady = true

                if (active) scheduleListening()
            }
        }
    }

    private fun scheduleListening() {
        if (!active || listening || speaking) return

        handler.removeCallbacksAndMessages(null)

        handler.postDelayed({
            if (active && !listening && !speaking) {
                startListening()
            }
        }, 700)
    }

    private fun startListening() {
        if (!active || listening || speaking) return

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("Voice recognition उपलब्ध नहीं है")
            return
        }

        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(this)

            recognizer?.setRecognitionListener(
                object : RecognitionListener {

                    override fun onReadyForSpeech(params: Bundle?) {
                        listening = true
                        updateNotification("NIGHT आपकी आवाज सुन रहा है")
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {}

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        listening = false
                    }

                    override fun onError(error: Int) {
                        listening = false

                        if (active) {
                            scheduleListening()
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        listening = false

                        val message = results
                            ?.getStringArrayList(
                                SpeechRecognizer.RESULTS_RECOGNITION
                            )
                            ?.firstOrNull()
                            .orEmpty()

                        if (message.isNotBlank()) {
                            processMessage(message)
                        } else {
                            scheduleListening()
                        }
                    }

                    override fun onPartialResults(results: Bundle?) {}

                    override fun onEvent(
                        eventType: Int,
                        params: Bundle?
                    ) {}
                }
            )

            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    "hi-IN"
                )
                putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    false
                )
            }

            recognizer?.startListening(intent)

        } catch (e: Exception) {
            listening = false
            updateNotification("आवाज़ शुरू नहीं हो पाई")
            scheduleListening()
        }
    }

    private fun processMessage(message: String) {
        if (!active) return

        updateNotification("NIGHT जवाब तैयार कर रहा है")

        scope.launch {
            try {
                val result = api.chat(message, history)

                history.add("user" to message)
                history.add("assistant" to result.reply)

                while (history.size > 24) {
                    history.removeAt(0)
                }

                updateNotification("NIGHT जवाब दे रहा है")

                // सुरक्षा: Background में बिना पुष्टि के
                // कोई फोन, मैसेज या पोस्ट नहीं किया जाएगा।

                speak(result.reply)

            } catch (e: Exception) {
                speak("माफ कीजिए, अभी सर्वर से कनेक्शन नहीं हो पाया।")
            }
        }
    }

    private fun speak(message: String) {
        if (!active) return

        if (!ttsReady || tts == null) {
            scheduleListening()
            return
        }

        val clean = message
            .replace(Regex("[*#_`>]"), "")
            .take(3500)

        tts?.speak(
            clean,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "night-background-reply"
        )
    }

    private fun stopVoiceService() {
        active = false
        listening = false
        speaking = false

        handler.removeCallbacksAndMessages(null)

        recognizer?.runCatching {
            cancel()
            destroy()
        }
        recognizer = null

        tts?.stop()

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        active = false
        handler.removeCallbacksAndMessages(null)

        recognizer?.runCatching {
            cancel()
            destroy()
        }

        tts?.runCatching {
            stop()
            shutdown()
        }

        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
