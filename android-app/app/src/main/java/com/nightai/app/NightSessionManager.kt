
package com.nightai.app

import android.content.Context
import java.util.UUID

data class NightSession(
    val sessionId: String,
    val startedAt: Long,
    val isActive: Boolean
)

class NightSessionManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("night_sessions", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_STARTED_AT = "started_at"
        private const val KEY_IS_ACTIVE = "is_active"
    }

    @Synchronized
    fun startSession(): NightSession {
        val session = NightSession(
            sessionId = UUID.randomUUID().toString(),
            startedAt = System.currentTimeMillis(),
            isActive = true
        )

        prefs.edit()
            .putString(KEY_SESSION_ID, session.sessionId)
            .putLong(KEY_STARTED_AT, session.startedAt)
            .putBoolean(KEY_IS_ACTIVE, true)
            .apply()

        return session
    }

    @Synchronized
    fun getActiveSession(): NightSession? {
        if (!prefs.getBoolean(KEY_IS_ACTIVE, false)) {
            return null
        }

        val id = prefs.getString(KEY_SESSION_ID, null)
            ?: return null

        val startedAt = prefs.getLong(KEY_STARTED_AT, 0L)

        return NightSession(
            sessionId = id,
            startedAt = startedAt,
            isActive = true
        )
    }

    fun isSessionActive(): Boolean {
        return getActiveSession() != null
    }

    @Synchronized
    fun endSession(): Boolean {
        val wasActive = isSessionActive()

        prefs.edit()
            .putBoolean(KEY_IS_ACTIVE, false)
            .apply()

        return wasActive
    }

    @Synchronized
    fun clearSession() {
        prefs.edit().clear().apply()
    }
}
