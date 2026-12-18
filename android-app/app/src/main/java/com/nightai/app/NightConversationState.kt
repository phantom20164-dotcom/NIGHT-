
package com.nightai.app

enum class NightConversationStatus {
    IDLE,
    LISTENING,
    THINKING,
    RESPONDING,
    ERROR
}

data class NightConversationState(
    val status: NightConversationStatus = NightConversationStatus.IDLE,
    val message: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

class NightConversationStateManager {

    @Volatile
    private var currentState = NightConversationState()

    @Synchronized
    fun getState(): NightConversationState {
        return currentState
    }

    @Synchronized
    fun setState(
        status: NightConversationStatus,
        message: String = ""
    ): NightConversationState {
        currentState = NightConversationState(
            status = status,
            message = message,
            updatedAt = System.currentTimeMillis()
        )
        return currentState
    }

    fun setListening(): NightConversationState {
        return setState(NightConversationStatus.LISTENING, "Listening...")
    }

    fun setThinking(): NightConversationState {
        return setState(NightConversationStatus.THINKING, "Thinking...")
    }

    fun setResponding(): NightConversationState {
        return setState(NightConversationStatus.RESPONDING, "Responding...")
    }

    fun setIdle(): NightConversationState {
        return setState(NightConversationStatus.IDLE, "")
    }

    fun setError(message: String): NightConversationState {
        return setState(NightConversationStatus.ERROR, message)
    }
}
