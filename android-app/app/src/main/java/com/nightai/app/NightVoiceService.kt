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

        // MainActivity इसी से जानती है कि voice चालू है या बंद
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

    private var ttsReady = false
    private var active = false
    private var paused = false
    private var beepMuted = false

    // beep (टन) की आवाज़ दबाने के लिए: सुनना शुरू होते ही थोड़ी देर music stream mute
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

    // Prefer Android on-device speech recognition for offline use.
    // Hindi offline recognition requires a Hindi model installed on the phone.
    private fun newRecognizer(): SpeechRecognizer {
        return if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        ) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        } else {
            // Fallback to the phone's default recognition service.
            SpeechRecognizer.createSpeechRecognizer(this)
        }
    }

    // अगर बोलना शुरू होने की खबर न आए तो सुनना हमेशा के लिए न अटके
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

                // सबसे पहले हमेशा startForeground, वरना Android app crash कर देता है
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

                // अब server के बिना भी voice चलेगी (ऑफलाइन मोड)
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
                // Google TTS नहीं मिला तो फ़ोन का default engine आज़माओ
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

                    // Hindi आवाज़ फ़ोन में नहीं है: इसी वजह से बोलना चुप या अजीब होता है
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

    // Female awaaz chunna: pehle "female" naam wali voice, warna pitch thoda upar
    private fun applyFemaleVoice(engine: TextToSpeech) {
        try {
            val lang = engine.language?.language ?: "hi"
            val all = engine.voices?.filter {
                it.locale.language == lang &&
                    !it.isNetworkConnectionRequired &&
                    !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
            }.orEmpty()

            val female = all.firstOrNull { it.name.contains("female", true) }
                ?: all.firstOrNull { it.name.contains("-hia-") || it.name.contains("-hic-") }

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

                        recognizer?.runCatching {
                            destroy()
                        }

                        recognizer = null

                        if (active) {

                            // pehle error dikhao, chup-chap fail na ho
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
                            updateNotification(errText)

                            retryDelay = when (error) {

                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                    10000L

                                SpeechRecognizer.ERROR_NETWORK,
                                SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                    5000L

                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                                    3000L

                                11, 12, 13 -> // server disconnected / language errors
                                    4000L

                                else ->
                                    1500L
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
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    false
                )

                // Prefer offline recognition; actual availability depends on the installed speech model.
                putExtra(
                    RecognizerIntent.EXTRA_PREFER_OFFLINE,
                    true
                )

                // बात पूरी होने तक रुको: बीच में सुनना न कटे
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                    2500L
                )
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                    2000L
                )
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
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

        // 1. सबसे पहले फोन कंट्रोल और पहले से उपलब्ध ऑफलाइन कमांड
        val phoneReply = try {
            PhoneBrain.handle(applicationContext, message)
        } catch (e: Exception) {
            null
        }

        if (phoneReply != null) {
            speak(phoneReply)
            return
        }

        // 2. अतिरिक्त ऑफलाइन बातचीत
        val offlineReply = try {
            OfflineConversationBrain.answer(message)
        } catch (e: Exception) {
            null
        }

        if (offlineReply != null) {
            speak(offlineReply)
            return
        }

        // 3. इंटरनेट/server उपलब्ध न हो तो सुरक्षित offline fallback
        if (!Config.isReady(this)) {
            speak(
                "यह सवाल मेरी Offline जानकारी में अभी उपलब्ध नहीं है। इंटरनेट कनेक्शन मिलने पर मैं बेहतर जवाब दे सकूँगा।"
            )
            return
        }

        // 4. Online AI fallback
        scope.launch {
            try {
                val result = api.chat(
                    message,
                    history
                )

                if (!active) return@launch

                history.add("user" to message)
                history.add("assistant" to result.reply)

                while (history.size > 24) {
                    history.removeAt(0)
                }

                updateNotification("NIGHT जवाब दे रहा है")
                speak(result.reply)

            } catch (e: Exception) {
                if (active) {
                    speak(
                        "अभी Online Server से कनेक्शन नहीं हो पाया। मैं Offline Mode में तैयार हूँ।"
                    )
                }
            }
        }
    }

    private fun speak(message: String) {

        if (!active) return

        unmuteBeep()

        if (!ttsReady || tts == null) {
            updateNotification("आवाज़ (TTS) अभी तैयार नहीं है")
            scheduleListening()
            return
        }

        val cleanMessage = message
            .replace(Regex("[*#_`>]"), "")
            .take(3500)

        speaking = true
        handler.removeCallbacks(speakGuard)
        handler.postDelayed(speakGuard, 8000L + cleanMessage.length * 120L)

        val result = tts?.speak(
            cleanMessage,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "night-background-reply"
        )

        if (result == TextToSpeech.ERROR) {
            handler.removeCallbacks(speakGuard)
            speaking = false
            scheduleListening()
        }
    }

    // माइक छोड़ देता है ताकि Gboard की आवाज़ से टाइपिंग चल सके
    private fun pauseVoice() {

        if (!active) return

        paused = true
        listening = false
        speaking = false

        handler.removeCallbacksAndMessages(null)
        unmuteBeep()

        recognizer?.runCatching {
            cancel()
            destroy()
        }

        recognizer = null

        tts?.runCatching { stop() }

        getSystemService(NotificationManager::class.java).notify(
            NOTIFICATION_ID,
            makeNotification("रुका हुआ है, माइक खाली है")
        )
    }

    private fun resumeVoice() {

        if (!active) return

        paused = false
        retryDelay = 1000L

        getSystemService(NotificationManager::class.java).notify(
            NOTIFICATION_ID,
            makeNotification("NIGHT तैयार है")
        )

        scheduleListening()
    }

    private fun stopVoiceService() {

        paused = false

        active = false
        setRunning(false)
        listening = false
        speaking = false

        handler.removeCallbacksAndMessages(null)
        unmuteBeep()

        recognizer?.runCatching {
            cancel()
            destroy()
        }

        recognizer = null

        tts?.runCatching {
            stop()
        }

        stopForeground(STOP_FOREGROUND_REMOVE)

        stopSelf()
    }

    override fun onDestroy() {

        active = false
        setRunning(false)

        handler.removeCallbacksAndMessages(null)
        unmuteBeep()

        recognizer?.runCatching {
            cancel()
            destroy()
        }

        recognizer = null

        tts?.runCatching {
            stop()
            shutdown()
        }

        tts = null

        scope.cancel()

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
