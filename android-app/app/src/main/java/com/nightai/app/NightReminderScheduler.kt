
package com.nightai.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.concurrent.TimeUnit

object NightReminderScheduler {

    /**
     * Schedule a reminder at a specific future time.
     *
     * reminderId must be unique for each reminder.
     */
    fun scheduleAt(
        context: Context,
        reminderId: Int,
        title: String,
        message: String,
        triggerAtMillis: Long
    ): Boolean {

        if (reminderId <= 0) return false

        if (triggerAtMillis <= System.currentTimeMillis()) {
            return false
        }

        return try {

            val alarmManager = context.getSystemService(
                Context.ALARM_SERVICE
            ) as AlarmManager

            val pendingIntent = createPendingIntent(
                context = context,
                reminderId = reminderId,
                title = title,
                message = message
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }

            true

        } catch (_: Exception) {
            false
        }
    }

    /**
     * Schedule a reminder after a number of minutes.
     */
    fun scheduleAfterMinutes(
        context: Context,
        reminderId: Int,
        title: String,
        message: String,
        minutes: Long
    ): Boolean {

        if (minutes <= 0) return false

        val delay = TimeUnit.MINUTES.toMillis(minutes)

        val triggerTime = System.currentTimeMillis() + delay

        return scheduleAt(
            context,
            reminderId,
            title,
            message,
            triggerTime
        )
    }

    /**
     * Cancel a previously scheduled reminder.
     */
    fun cancel(
        context: Context,
        reminderId: Int
    ): Boolean {

        if (reminderId <= 0) return false

        return try {

            val alarmManager = context.getSystemService(
                Context.ALARM_SERVICE
            ) as AlarmManager

            val intent = Intent(
                context,
                NightReminderReceiver::class.java
            )

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                reminderId,
                intent,
                PendingIntent.FLAG_NO_CREATE or
                    PendingIntent.FLAG_IMMUTABLE
            )

            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }

            true

        } catch (_: Exception) {
            false
        }
    }

    private fun createPendingIntent(
        context: Context,
        reminderId: Int,
        title: String,
        message: String
    ): PendingIntent {

        val intent = Intent(
            context,
            NightReminderReceiver::class.java
        ).apply {
            putExtra(
                NightReminderReceiver.EXTRA_TITLE,
                title
            )

            putExtra(
                NightReminderReceiver.EXTRA_MESSAGE,
                message
            )

            putExtra(
                NightReminderReceiver.EXTRA_ID,
                reminderId
            )
        }

        return PendingIntent.getBroadcast(
            context,
            reminderId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )
    }
}
