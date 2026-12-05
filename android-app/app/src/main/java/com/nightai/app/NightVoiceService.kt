package com.nightai.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

class NightVoiceService : Service() {

    companion object {
        const val ACTION_START = "com.nightai.app.START_VOICE"
        const val ACTION_STOP = "com.nightai.app.STOP_VOICE"
        const val ACTION_PAUSE = "com.nightai.app.PAUSE_VOICE"
        const val ACTION_RESUME = "com.nightai.app.RESUME_VOICE"

        private const val CHANNEL_ID = "night_voice_channel"
        private const val NOTIFICATION_ID = 301

        private val _state = MutableStateFlow(false)
        val state: StateFlow<Boolean> = _state

        internal fun setRunning(value: Boolean) {
            _state.value = value
        }
    }

    private val handler = Handler(Looper.getMainLooper())

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main
    )

    private var recognizer: SpeechRecognizer? = null
    private var recognizerIsOffline = false
    private var tts: TextToSpeech? = null

    private var ttsReady = false
    private var active = false
    private var paused = false
    private var beepMuted = false

    private val unmuteRunnable = Runnable { unmuteBeep() }

    private fun muteBeep() {
        if (beepMuted) return
        try {
            val am = getSystemService(AudioManager::class.java)
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_MUTE,
                0
            )
            beepMuted = true
        } catch (e: Exception) {
        }
    }

    private fun unmuteBeep() {
        if (!beepMuted) return
        try {
            val am = getSystemService(AudioManager::class.java)
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_UNMUTE,
                0
            )
        } catch (e: Exception) {
        }
        beepMuted = false
    }

    private fun newRecognizer(forceOnline: Boolean = false): SpeechRecognizer {
        if (
            !forceOnline &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        ) {
            recognizerIsOffline = true
            return SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        }

        recognizerIsOffline = false
        val google = ComponentName(
            "com.google.android.googlequicksearchbox",
            "com.google.android.voicesearch.serviceapi.GoogleRecognitionService"
        )
        return try {
            packageManager.getServiceInfo(google, 0)
            SpeechRecognizer.createSpeechRecognizer(this, google)
        } catch (e: Exception) {
            SpeechRecognizer.createSpeechRecognizer(this)
        }
    }

    private val speakGuard = Runnable {
        if (speaking) {
            speaking = false
            scheduleListening()
        }
    }

    private var listening = false
    private var speaking = false
    private var retryDelay = 1000L

    private val history = mutableListOf<Pair<String, String>>()

    private lateinit var api: NightApi

    private val retryRunnable = Runnable {
        if (active && !paused && !listening && !speaking) {
            startListening()
        }
    }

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

            ACTION_START -> {

                if (active) return START_NOT_STICKY

                try {
                    val notification = makeNotification("NIGHT तैयार है")

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(
                            NOTIFICATION_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                } catch (e: Exception) {
                    stopVoiceService()
                    return START_NOT_STICKY
                }

                val micGranted = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

                if (!micGranted) {
                    stopVoiceService()
                    return START_NOT_STICKY
                }

                active = true
                setRunning(true)
                retryDelay = 1000L

                scheduleListening()
            }

            ACTION_STOP -> stopVoiceService()

            ACTION_PAUSE -> pauseVoice()

            ACTION_RESUME -> resumeVoice()

            else -> stopVoiceService()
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

            channel.description = "NIGHT AI Voice Service"

            getSystemService(
                NotificationManager::class.java
            ).createNotificationChannel(channel)
        }
    }

    private fun makeNotification(
        message: String
    ): Notification {

        val stopIntent = Intent(
            this,
            NightVoiceService::class.java
        ).setAction(ACTION_STOP)

        val toggleIntent = Intent(
            this,
            NightVoiceService::class.java
        ).setAction(if (paused) ACTION_RESUME else ACTION_PAUSE)

        val pendingToggle = PendingIntent.getService(
            this,
            303,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val pendingStop = PendingIntent.getService(
            this,
            302,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(
            this,
            CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("NIGHT AI")
            .setContentText(message)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(
                android.R.drawable.ic_media_pause,
                if (paused) "चालू करें" else "रोकें (Gboard माइक)",
                pendingToggle
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "STOP",
                pendingStop
            )
            .build()
    }

    private fun updateNotification(message: String) {
        if (!active || paused) return

        getSystemService(
            NotificationManager::class.java
        ).notify(
            NOTIFICATION_ID,
            makeNotification(message)
        )
    }

    private fun initializeTts(enginePackage: String? = "com.google.android.tts") {

        val onInit = TextToSpeech.OnInitListener { status ->

            if (status != TextToSpeech.SUCCESS && enginePackage != null) {
                tts?.runCatching { shutdown() }
                tts = null
                initializeTts(null)
                return@OnInitListener
            }

            if (status == TextToSpeech.SUCCESS) {

                val engine = tts ?: return@OnInitListener

                val hindi = engine.setLanguage(
                    Locale.forLanguageTag("hi-IN")
                )

                if (
                    hindi == TextToSpeech.LANG_MISSING_DATA ||
                    hindi == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    engine.setLanguage(Locale.US)

                    updateNotification("Hindi आवाज़ डाउनलोड करें: Settings > Text-to-speech")

                    try {
                        startActivity(
                            Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (e: Exception) {
                    }
                }

                engine.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )

                applyFemaleVoice(engine)

                engine.setOnUtteranceProgressListener(
                    object : UtteranceProgressListener() {

                        override fun onStart(utteranceId: String?) {
                            speaking = true
                        }

                        override fun onDone(utteranceId: String?) {
                            handler.removeCallbacks(speakGuard)
                            speaking = false
                            handler.post { scheduleListening() }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            handler.removeCallbacks(speakGuard)
                            speaking = false
                            handler.post { scheduleListening() }
                        }
                    }
                )

                ttsReady = true

                if (active) {
                    scheduleListening()
                }

            } else {
                ttsReady = false
            }
        }

        tts = if (enginePackage != null) {
            TextToSpeech(this, onInit, enginePackage)
        } else {
            TextToSpeech(this, onInit)
        }
    }

    private fun applyFemaleVoice(engine: TextToSpeech) {
        try {
            val lang = engine.language?.language ?: "hi"

            val allHindiVoices = engine.voices?.filter {
                it.locale.language == lang &&
                    !it.features.contains(
                        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED
                    )
            }.orEmpty()

            val offlineHindiVoices = allHindiVoices.filter {
                !it.isNetworkConnectionRequired
            }

            val availableHindiVoices =
                offlineHindiVoices.ifEmpty { allHindiVoices }

            val female = availableHindiVoices.firstOrNull {
                it.name.contains("female", true)
            } ?: availableHindiVoices.firstOrNull {
                it.name.contains("-hia-") || it.name.contains("-hic-")
            } ?: availableHindiVoices.firstOrNull()

            if (female != null) {
                engine.voice = female
            }

            engine.setPitch(1.2f)
            engine.setSpeechRate(1.0f)
                    } catch (e: Exception) {
            engine.setPitch(1.25f)
        }
    }

    private fun scheduleListening() {

        if (!active || paused || listening || speaking) return

        handler.removeCallbacks(retryRunnable)

        handler.postDelayed(
            retryRunnable,
            retryDelay
        )
    }

    private fun startListening(forceOnline: Boolean = false) {

        if (!active || paused || listening || speaking) return

        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            stopVoiceService()
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {

            updateNotification("Voice Recognition उपलब्ध नहीं है")

            retryDelay = 10000L
            scheduleListening()
            return
        }

        try {

            if (recognizer == null || forceOnline) {

                recognizer?.destroy()

                recognizer = newRecognizer(forceOnline)

                recognizer?.setRecognitionListener(
                    object : RecognitionListener {

                        override fun onReadyForSpeech(params: Bundle?) {
                            listening = true
                            updateNotification("NIGHT सुन रहा है...")
                        }

                        override fun onBeginningOfSpeech() {
                            listening = true
                        }

                        override fun onRmsChanged(rmsdB: Float) {}

                        override fun onBufferReceived(buffer: ByteArray?) {}

                        override fun onEndOfSpeech() {
                            listening = false
                        }

                        override fun onError(error: Int) {

                            listening = false

                            if (
                                recognizerIsOffline &&
                                error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                            ) {
                                recognizer?.destroy()
                                recognizer = null

                                handler.postDelayed({
                                    if (active && !paused) {
                                        startListening(true)
                                    }
                                }, 500)

                                return
                            }

                            retryDelay = when (error) {
                                SpeechRecognizer.ERROR_NETWORK,
                                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> 5000L

                                SpeechRecognizer.ERROR_NO_MATCH,
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 1000L

                                else -> 3000L
                            }

                            scheduleListening()
                        }

                        override fun onResults(results: Bundle?) {

                            listening = false

                            val matches = results?.getStringArrayList(
                                SpeechRecognizer.RESULTS_RECOGNITION
                            )

                            val text = matches?.firstOrNull()?.trim()

                            if (!text.isNullOrEmpty()) {
                                retryDelay = 1000L
                                handleUserText(text)
                            } else {
                                scheduleListening()
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {}

                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    }
                )
            }

            val speechIntent = Intent(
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
                    RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                    "hi-IN"
                )

                putExtra(
                    RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE,
                    false
                )

                putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    false
                )

                putExtra(
                    RecognizerIntent.EXTRA_MAX_RESULTS,
                    3
                )

                putExtra(
                    RecognizerIntent.EXTRA_PREFER_OFFLINE,
                    recognizerIsOffline
                )
            }

            recognizer?.startListening(speechIntent)

        } catch (e: Exception) {

            listening = false
            retryDelay = 3000L
            scheduleListening()
        }
    }

    private fun handleUserText(text: String) {

        if (!active || paused) return

        history.add("user" to text)

        updateNotification("आपने कहा: $text")

        scope.launch {

            try {

                val answer = getAiResponse(text)

                if (answer.isNotBlank()) {
                    history.add("assistant" to answer)
                    speak(answer)
                } else {
                    scheduleListening()
                }

            } catch (e: Exception) {

                val offlineAnswer = getOfflineResponse(text)

                if (offlineAnswer.isNotBlank()) {
                    history.add("assistant" to offlineAnswer)
                    speak(offlineAnswer)
                } else {
                    speak("माफ कीजिए, अभी जवाब नहीं मिल पाया।")
                }
            }
        }
    }

    private suspend fun getAiResponse(
        userText: String
    ): String {

        return try {

            // पहले Online AI API से जवाब लेने की कोशिश
            val onlineAnswer = api.sendMessage(
                userText,
                history.takeLast(10)
            )

            if (!onlineAnswer.isNullOrBlank()) {
                onlineAnswer
            } else {
                getOfflineResponse(userText)
            }

        } catch (e: Exception) {

            getOfflineResponse(userText)
        }
    }

    private fun getOfflineResponse(
        userText: String
    ): String {

        val text = userText.lowercase(Locale.getDefault())

        return when {

            text.contains("नमस्ते") ||
                text.contains("हेलो") ||
                text.contains("hello") -> {
                "नमस्ते! मैं NIGHT AI हूं। बताइए, मैं आपकी क्या मदद कर सकती हूं?"
            }

            text.contains("समय") ||
                text.contains("time") -> {
                "माफ कीजिए, अभी मेरे पास समय की जानकारी उपलब्ध नहीं है।"
            }

            text.contains("नाम") ||
                text.contains("name") -> {
                "मेरा नाम NIGHT AI है।"
            }

            text.contains("तुम कौन") ||
                text.contains("who are you") -> {
                "मैं NIGHT AI हूं, आपकी Offline और Online AI Assistant."
            }

            text.contains("धन्यवाद") ||
                text.contains("thank") -> {
                "आपका स्वागत है!"
            }

            text.contains("कैसे हो") ||
                text.contains("how are you") -> {
                "मैं ठीक हूं। आप बताइए, आपकी क्या मदद कर सकती हूं?"
            }

            else -> {
                "अभी इंटरनेट उपलब्ध नहीं है। मैं Offline Mode में सीमित जवाब दे सकती हूं।"
            }
        }
    }

    private fun speak(text: String) {

        if (!active || paused) return

        if (!ttsReady || tts == null) {
            scheduleListening()
            return
        }

        try {

            speaking = true

            handler.removeCallbacks(speakGuard)

            handler.postDelayed(
                speakGuard,
                30000L
            )

            updateNotification("NIGHT जवाब दे रहा है...")

            tts?.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "NIGHT_${System.currentTimeMillis()}"
            )

        } catch (e: Exception) {

            speaking = false
            handler.removeCallbacks(speakGuard)
            scheduleListening()
        }
    }

    private fun pauseVoice() {

        paused = true

        handler.removeCallbacks(retryRunnable)
        handler.removeCallbacks(speakGuard)

        try {
            recognizer?.cancel()
            tts?.stop()
        } catch (e: Exception) {
        }

        listening = false
        speaking = false

        updateNotification("NIGHT Voice रुका हुआ है")
    }

    private fun resumeVoice() {

        if (!active) return

        paused = false

        updateNotification("NIGHT फिर से सुन रहा है")

        scheduleListening()
    }

    private fun stopVoiceService() {

        active = false
        paused = false

        setRunning(false)

        handler.removeCallbacks(retryRunnable)
        handler.removeCallbacks(speakGuard)
        handler.removeCallbacks(unmuteRunnable)

        try {
            recognizer?.cancel()
            recognizer?.destroy()
            recognizer = null

            tts?.stop()
            tts?.shutdown()
            tts = null

        } catch (e: Exception) {
        }

        listening = false
        speaking = false
        ttsReady = false

        unmuteBeep()

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {

        stopVoiceService()

        scope.cancel()

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
