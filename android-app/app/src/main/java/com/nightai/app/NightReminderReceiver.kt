
package com.nightai.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class NightReminderReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "night_reminders"
        const val EXTRA_TITLE = "reminder_title"
        const val EXTRA_MESSAGE = "reminder_message"
        const val EXTRA_ID = "reminder_id"
    }

    override fun onReceive(context: Context, intent: Intent) {

        val title = intent.getStringExtra(EXTRA_TITLE)
            ?: "NIGHT AI Reminder"

        val message = intent.getStringExtra(EXTRA_MESSAGE)
            ?: "आपका Reminder आ गया है।"

        val id = intent.getIntExtra(EXTRA_ID, 1001)

        createChannel(context)

        val notification = NotificationCompat.Builder(
            context,
            CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        try {
            manager.notify(id, notification)
        } catch (_: SecurityException) {
            // Notification permission may not be granted.
        }
    }

    private fun createChannel(context: Context) {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "NIGHT Reminders",
                NotificationManager.IMPORTANCE_HIGH
            )

            channel.description =
                "NIGHT AI scheduled reminders"

            val manager = context.getSystemService(
                NotificationManager::class.java
            )

            manager.createNotificationChannel(channel)
        }
    }
}
