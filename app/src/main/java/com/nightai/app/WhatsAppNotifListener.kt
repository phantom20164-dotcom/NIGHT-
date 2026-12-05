package com.nightai.app

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class WhatsAppNotifListener : NotificationListenerService() {

    companion object {
        private val messages = mutableListOf<String>()

        /** जमा हुए सारे मैसेज एक बार में लौटाता है और फिर सूची ख़ाली कर देता है। */
        fun takeAll(): String? = synchronized(messages) {
            if (messages.isEmpty()) return null
            val s = messages.joinToString(". ")
            messages.clear()
            s
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != "com.whatsapp" && sbn.packageName != "com.whatsapp.w4b") return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val e = n.extras
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return
        synchronized(messages) {
            messages.add("$title ने कहा: $text")
            if (messages.size > 30) messages.removeAt(0)
        }
    }
}
