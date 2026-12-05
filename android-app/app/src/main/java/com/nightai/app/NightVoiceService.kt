
package com.nightai.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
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
    private var tts: TextToSpeech? = null

    private var useSystemDefaultRecognizer = false
    private var recognitionMode = NightSpeechMode.Mode.OFFLINE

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

    private fun newRecognizer(): SpeechRecognizer {
        if (useSystemDefaultRecognizer) {
            recognitionMode = NightSpeechMode.Mode.SYSTEM_DEFAULT
            return SpeechRecognizer.createSpeechRecognizer(this)
        }

        val selection = NightSpeechMode.select(this)
            ?: throw IllegalStateException("Speech recognition unavailable")

        recognitionMode = selection.mode
        return selection.recognizer
    }

    private fun shouldFallbackToSystemRecognizer(error: Int): Boolean {
        if (recognitionMode != NightSpeechMode.Mode.OFFLINE) return false

        return error == SpeechRecognizer.ERROR_NETWORK ||
            error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
            error == SpeechRecognizer.ERROR_SERVER ||
            error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED ||
            error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
            error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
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

            ACTION_STOP -> {
                stopVoiceService()
            }

            ACTION_PAUSE -> {
                pauseVoice()
            }

            ACTION_RESUME -> {
                resumeVoice()
            }

            else -> {
                stopVoiceService()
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

                    updateNotification(
                        "Hindi आवाज़ डाउनलोड करें: Settings > Text-to-speech"
                    )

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

            val all = engine.voices?.filter {
                it.locale.language == lang &&
                    !it.isNetworkConnectionRequired &&
                    !it.features.contains(
                        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED
                    )
            }.orEmpty()

            val female = all.firstOrNull {
                it.name.contains("female", true)
            } ?: all.firstOrNull {
                it.name.contains("-hia-") ||
                    it.name.contains("-hic-")
            }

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

    private fun startListening() {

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

            handler.removeCallbacks(retryRunnable)

            recognizer?.runCatching {
                cancel()
                destroy()
            }

            recognizer = newRecognizer()

            recognizer?.setRecognitionListener(

                object : RecognitionListener {

                    override fun onReadyForSpeech(params: Bundle?) {
                        listening = true
                        retryDelay = 1000L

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

                        val trySystemFallback =
                            shouldFallbackToSystemRecognizer(error)

                        if (trySystemFallback) {
                            useSystemDefaultRecognizer = true
                        }

                        recognizer?.runCatching {
                            destroy()
                        }

                        recognizer = null

                        if (active) {

                            val errText = when (error) {
                                SpeechRecognizer.ERROR_NO_MATCH,
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                    "NIGHT आपकी आवाज सुन रहा है"

                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                    "माइक की अनुमति नहीं है"

                                SpeechRecognizer.ERROR_NETWORK,
                                SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                    "इंटरनेट जाँचें (voice error $error)"

                                else ->
                                    "Voice error कोड $error"
                            }

                            if (trySystemFallback) {
                                updateNotification(
                                    "Offline Hindi मॉडल उपलब्ध नहीं; Default Voice आज़मा रहा है"
                                )
                                retryDelay = 700L
                            } else {
                                updateNotification(errText)
                            }

                            retryDelay = if (trySystemFallback) {
                                700L
                            } else {
                                when (error) {

                                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                        10000L

                                    SpeechRecognizer.ERROR_NETWORK,
                                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                        5000L

                                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                                        3000L

                                    11, 12, 13 ->
                                        4000L

                                    else ->
                                        1500L
                                }
                            }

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

                        recognizer?.runCatching {
                            destroy()
                        }

                        recognizer = null

                        if (message.isNotBlank()) {
                            processMessage(message)
                        } else {
                            scheduleListening()
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {}

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                }
            )

            val speechIntent = NightSpeechMode.createIntent(
                this,
                recognitionMode
            ).apply {

                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                    2500L
                )

                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                    2000L
                )
            }

            muteBeep()

            handler.removeCallbacks(unmuteRunnable)
            handler.postDelayed(unmuteRunnable, 700L)

            recognizer?.startListening(speechIntent)

        } catch (e: Exception) {

            listening = false

            recognizer?.runCatching {
                destroy()
            }

            recognizer = null

            retryDelay = 3000L

            scheduleListening()
        }
    }

    private fun processMessage(message: String) {

        if (!active) return

        updateNotification("NIGHT सोच रहा है")

        // Phone commands
        val phoneReply = try {
            PhoneBrain.handle(applicationContext, message)
        } catch (e: Exception) {
            null
        }

        if (phoneReply != null) {
            speak(phoneReply)
            return
        }

        // Offline conversation
        val offlineReply = try {
            LocalBrain.answer(message)
        } catch (e: Exception) {
            null
        }

        if (offlineReply != null) {
            speak(offlineReply)
            return
        }

        // Offline fallback if server is unavailable
        if (!Config.isReady(this)) {
            speak(
                "यह सवाल मेरी Offline जानकारी में अभी उपलब्ध नहीं है। इंटरनेट कनेक्शन मिलने पर मैं बेहतर जवाब दे सकूँगा।"
            )
            return
        }

        // Online AI
        scope.launch {
            try {
                val result = api.chat(message, history.toList())

                history.add("user" to message)
                history.add("assistant" to result.reply)

                while (history.size > 24) {
          
