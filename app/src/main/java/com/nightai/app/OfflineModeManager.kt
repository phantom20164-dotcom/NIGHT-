package com.nightai.app

import android.content.Context

class OfflineModeManager(context: Context) {

    private val connection = ConnectionMonitor(context)
    private val offline = OfflineCommandEngine(context)
    private val speech = OfflineSpeech(context)

    fun isOffline(): Boolean {
        return !connection.isOnline()
    }

    fun process(command: String): String {
        val answer = offline.execute(command)
        speech.speak(answer)
        return answer
    }

    fun stopSpeaking() {
        speech.stop()
    }

    fun close() {
        speech.close()
    }
}
