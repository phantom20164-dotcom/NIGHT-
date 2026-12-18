
package com.nightai.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class NightNotificationResult(
    val success: Boolean,
    val message: String
)

class NightNotificationManager(context: Context) {

    private val appContext = context.applicationContext

    companion object {
        const val CHANNEL_ID = "night_ai_notifications"
        const val CHANNEL_NAME = "NIGHT AI Notifications"
    }

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "NIGHT AI reminders and updates"
            }

            val manager = appContext.getSystemService(
                Context.NOTIFICATION_SERVICE
            ) as NotificationManager

            manager.createNotificationChannel(channel)
        }
    }

    fun showNotification(
        notificationId: Int,
        title: String,
        message: String
    ): NightNotificationResult {

        if (title.isBlank() || message.isBlank()) {
            return NightNotificationResult(
                false,
                "Title and message cannot be empty."
            )
        }

        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return NightNotificationResult(
                false,
                "Notification permission is not granted."
            )
        }

        return try {
            val notification = NotificationCompat.Builder(
                appContext,
                CHANNEL_ID
            )
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText(message)
                )
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat
                .from(appContext)
                .notify(notificationId, notification)

            NightNotificationResult(
                true,
                "Notification displayed."
            )

        } catch (exception: SecurityException) {
            NightNotificationResult(
                false,
                exception.message ?: "Notification permission denied."
            )
        } catch (exception: Exception) {
            NightNotificationResult(
                false,
                exception.message ?: "Notification failed."
            )
        }
    }

    fun cancelNotification(notificationId: Int) {
        NotificationManagerCompat
            .from(appContext)
            .cancel(notificationId)
    }

    fun cancelAllNotifications() {
        NotificationManagerCompat
            .from(appContext)
            .cancelAll()
    }
}
