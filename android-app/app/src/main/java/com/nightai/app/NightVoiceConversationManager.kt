
package com.nightai.app

enum class NightVoiceMode {
    OFFLINE,
    ONLINE,
    AUTO
}

enum class NightVoiceState {
    IDLE,
    LISTENING,
    PROCESSING,
    SPEAKING,
    ERROR
}

data class NightVoiceSession(
    val sessionId: String,
    val mode: NightVoiceMode,
    val state: NightVoiceState,
    val startedAt: Long
)

class NightVoiceConversationManager {

    private var currentMode = NightVoiceMode.AUTO
    private var currentState = NightVoiceState.IDLE
    private var currentSession: NightVoiceSession? = null

    fun setMode(mode: NightVoiceMode) {
        currentMode = mode
    }

    fun getMode(): NightVoiceMode {
        return currentMode
    }

    fun startSession(): NightVoiceSession {
        val session = NightVoiceSession(
            sessionId = java.util.UUID.randomUUID().toString(),
            mode = currentMode,
            state = NightVoiceState.LISTENING,
            startedAt = System.currentTimeMillis()
        )

        currentSession = session
        currentState = NightVoiceState.LISTENING

        return session
    }

    fun updateState(state: NightVoiceState): Boolean {
        if (currentSession == null) return false

        currentState = state

        currentSession = currentSession?.copy(
            state = state
        )

        return true
    }

    fun getCurrentState(): NightVoiceState {
        return currentState
    }

    fun getCurrentSession(): NightVoiceSession? {
        return currentSession
    }

    fun finishSession() {
        currentSession = null
        currentState = NightVoiceState.IDLE
    }

    fun isSessionActive(): Boolean {
        return currentSession != null
    }

    fun resolveMode(isInternetAvailable: Boolean): NightVoiceMode {
        return when (currentMode) {
            NightVoiceMode.OFFLINE -> NightVoiceMode.OFFLINE
            NightVoiceMode.ONLINE -> {
                if (isInternetAvailable) {
                    NightVoiceMode.ONLINE
                } else {
                    NightVoiceMode.OFFLINE
                }
            }
            NightVoiceMode.AUTO -> {
                if (isInternetAvailable) {
                    NightVoiceMode.ONLINE
                } else {
                    NightVoiceMode.OFFLINE
                }
            }
        }
    }
}
