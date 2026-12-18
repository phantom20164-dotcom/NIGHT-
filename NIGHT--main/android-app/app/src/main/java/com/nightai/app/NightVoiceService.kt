package com.nightai.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

object NightBus {
    @Volatile
    var onLine: ((String) -> Unit)? = null
}

class NightVoiceService : Service() {

    companion object {
        const val ACTION_START = "com.nightai.app.START"
        const val ACTION_STOP = "com.nightai.app.STOP"

        private const val CHANNEL_ID = "night_voice"
        private const val NOTIF_ID = 77

        @Volatile
        var isRunning = false

        fun start(context: Context) {
            val intent = Intent(
                context,
                NightVoiceService::class.java
            ).setAction(ACTION_START)

            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, NightVoiceService::class.java)
                    .setAction(ACTION_STOP)
            )
        }
    }

    private var engine: OfflineVoiceEngine? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {
            shutdown()
            return START_NOT_STICKY
        }

        if (isRunning) return START_STICKY

        try {
            createChannel()

            val notification = buildNotification()

            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }

            val powerManager =
                getSystemService(Context.POWER_SERVICE) as PowerManager

            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "nightai:voice"
            ).apply {
                acquire(10 * 60 * 1000L)
            }

            engine = OfflineVoiceEngine(
                context = applicationContext,
                onReply = {
                    NightBus.onLine?.invoke("NIGHT: $it")
                },
                onHeard = {
                    NightBus.onLine?.invoke("तुम: $it")
                }
            )

            engine?.start()
            isRunning = true

            return START_STICKY

        } catch (exception: Exception) {

            try {
                NightData.init(applicationContext)
                NightData.addLog(
                    "s",
                    "Voice Service Error: ${exception.message ?: "Unknown"}"
                )
            } catch (_: Exception) {
            }

            shutdown()
            return START_NOT_STICKY
        }
    }

    private fun shutdown() {
        try {
            engine?.stop()
        } catch (_: Exception) {
        }

        engine = null

        try {
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
        } catch (_: Exception) {
        }

        wakeLock = null
        isRunning = false

        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            stopForeground(true)
        }

        stopSelf()
    }

    override fun onDestroy() {
        try {
            engine?.stop()
        } catch (_: Exception) {
        }

        engine = null

        try {
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
        } catch (_: Exception) {
        }

        wakeLock = null
        isRunning = false

        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(
                Context.NOTIFICATION_SERVICE
            ) as NotificationManager

            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "NIGHT AI Voice",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    private fun buildNotification(): Notification {

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or
                PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, NightVoiceService::class.java)
                .setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or
                PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("NIGHT AI")
            .setContentText("Voice Assistant चालू है")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openIntent)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_pause,
                    "बंद करो",
                    stopIntent
                ).build()
            )
            .setOngoing(true)
            .build()
    }
}
