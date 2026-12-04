package com.nightai.app

import android.content.Context
import android.content.Intent
import android.media.AudioManager

class MusicController(private val context: Context) {

    fun control(command: String): String {
        val audio = context.getSystemService(
            Context.AUDIO_SERVICE
        ) as AudioManager

        val text = command.lowercase().trim()

        return when {
            "volume up" in text || "आवाज बढ़ाओ" in text -> {
                audio.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI
                )
                "आवाज बढ़ा दी।"
            }

            "volume down" in text || "आवाज कम करो" in text -> {
                audio.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
                )
                "आवाज कम कर दी।"
            }

            "mute" in text || "आवाज बंद करो" in text -> {
                audio.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_MUTE,
                    AudioManager.FLAG_SHOW_UI
                )
                "आवाज म्यूट कर दी।"
            }

            "unmute" in text || "आवाज चालू करो" in text -> {
                audio.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_UNMUTE,
                    AudioManager.FLAG_SHOW_UI
                )
                "आवाज चालू कर दी।"
            }

            "next song" in text || "अगला गाना" in text -> {
                sendMediaButton(
                    Intent.ACTION_MEDIA_BUTTON,
                    android.view.KeyEvent.KEYCODE_MEDIA_NEXT
                )
                "अगला गाना चलाने की कमांड भेजी।"
            }

            "pause" in text || "गाना रोक" in text -> {
                sendMediaButton(
                    Intent.ACTION_MEDIA_BUTTON,
                    android.view.KeyEvent.KEYCODE_MEDIA_PAUSE
                )
                "गाना रोकने की कमांड भेजी।"
            }

            "play" in text || "गाना चलाओ" in text -> {
                sendMediaButton(
                    Intent.ACTION_MEDIA_BUTTON,
                    android.view.KeyEvent.KEYCODE_MEDIA_PLAY
                )
                "गाना चलाने की कमांड भेजी।"
            }

            else -> "Music command समझ नहीं आई।"
        }
    }

    private fun sendMediaButton(action: String, keyCode: Int) {
        val down = Intent(action).apply {
            putExtra(
                Intent.EXTRA_KEY_EVENT,
                android.view.KeyEvent(
                    android.view.KeyEvent.ACTION_DOWN,
                    keyCode
                )
            )
        }

        context.sendBroadcast(down)
    }
}
