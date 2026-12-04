package com.nightai.app

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import java.util.Locale

class OfflineAssistant(
    private val context: Context
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context, this)
    }

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            tts?.language = Locale("hi", "IN")
        }
    }

    fun speak(message: String) {
        if (ready) {
            tts?.speak(
                message,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "NIGHT_AI_OFFLINE"
            )
        }
    }

    fun openApp(packageName: String): Boolean {
        return try {
            val intent = context.packageManager
                .getLaunchIntentForPackage(packageName)

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    fun answer(question: String): String {
        val text = question.lowercase(Locale.ROOT)

        return when {
            "hello" in text || "नमस्ते" in text ->
                "नमस्ते! मैं NIGHT-AI हूँ।"

            "तुम कौन" in text ->
                "मैं NIGHT-AI आपका Offline Assistant हूँ।"

            "समय" in text ->
                "अभी समय है " +
                java.text.SimpleDateFormat(
                    "hh:mm a",
                    Locale.getDefault()
                ).format(java.util.Date())

            else ->
                "मैं अभी Offline Mode में हूँ। इस सवाल के लिए Online AI की जरूरत है।"
        }
    }

    fun close() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
