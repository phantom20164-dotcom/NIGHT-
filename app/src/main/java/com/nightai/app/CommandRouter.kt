package com.nightai.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class LocalAction {
    data class Call(val target: String) : LocalAction()
    data class OpenApp(val appKey: String) : LocalAction()
    data class YoutubeSearch(val query: String) : LocalAction()
    object ReadWhatsApp : LocalAction()
    data class Volume(val up: Boolean) : LocalAction()
    data class Say(val text: String) : LocalAction()
}

sealed class Route {
    data class Local(val action: LocalAction) : Route()
    data class Server(val text: String) : Route()
}

object CommandRouter {

    private val youtubeWords = listOf("youtube", "यूट्यूब", "यू ट्यूब", "utube", "यूटयूब")
    private val whatsappWords = listOf("whatsapp", "whats app", "व्हाट्सएप", "व्हाट्सऐप", "व्हाट्सअप", "वॉट्सऐप", "वॉट्सएप", "वाट्सएप")
    private val readWords = listOf("read", "padh", "पढ़", "पढ", "सुना", "suna", "sunao", "message", "msg", "मैसेज", "chat", "चैट")
    private val searchWords = listOf("search", "सर्च", "dhund", "ढूंढ", "ढूँढ", "chala", "चला", "play", "gana", "गाना", "song", "सॉन्ग", "video", "वीडियो")
    private val openWords = listOf("open", "khol", "खोल", "chalu", "चालू", "start", "शुरू", "shuru", "chalao", "चलाओ")
    private val callWords = listOf("call", "कॉल", "कोल", "dial", "डायल", "फोन लगा", "फ़ोन लगा", "phone laga", "phone kar", "फोन कर", "फ़ोन कर")
    private val volUp = listOf("volume badha", "volume up", "awaaz badha", "आवाज़ बढ़ा", "आवाज बढ़ा", "वॉल्यूम बढ़ा", "तेज़ करो", "tez karo")
    private val volDown = listOf("volume kam", "volume down", "awaaz kam", "आवाज़ कम", "आवाज कम", "वॉल्यूम कम", "धीरे करो", "dheere karo")

    val apps = mapOf(
        "camera" to listOf("camera", "कैमरा"),
        "chrome" to listOf("chrome", "क्रोम", "browser", "ब्राउज़र"),
        "settings" to listOf("settings", "सेटिंग"),
        "maps" to listOf("maps", "मैप", "google map")
    )

    private val fillers = setOf(
        "ko", "को", "kar", "कर", "karo", "करो", "karao", "कराओ", "karwao", "करवाओ",
        "do", "दो", "de", "दे", "laga", "लगा", "lagao", "लगाओ", "plz", "please", "pls",
        "ek", "एक", "mujhe", "मुझे", "mere", "मेरे", "se", "से", "baat", "बात",
        "call", "कॉल", "कोल", "phone", "फोन", "फ़ोन", "dial", "डायल", "karna", "करना",
        "hai", "है", "na", "ना", "zara", "ज़रा", "जरा", "pe", "पे", "par", "पर"
    )

    private fun has(t: String, words: List<String>) = words.any { t.contains(it) }

    fun route(raw: String): Route {
        val t = raw.lowercase().trim()
        if (t.isEmpty()) return Route.Local(LocalAction.Say("मैं सुन रहा हूँ, बोलिए।"))

        // 1) WhatsApp पढ़ना
        if (has(t, whatsappWords) && has(t, readWords)) {
            return Route.Local(LocalAction.ReadWhatsApp)
        }
        // 2) YouTube
        if (has(t, youtubeWords)) {
            if (has(t, searchWords)) {
                var q = t
                (youtubeWords + searchWords + openWords + listOf("पर", "par", "pe", "पे", "me", "में", "mein", "ka", "का", "ki", "की", "ko", "को"))
                    .forEach { q = q.replace(it, " ") }
                q = q.trim().replace(Regex("\\s+"), " ")
                return Route.Local(LocalAction.YoutubeSearch(q))
            }
            return Route.Local(LocalAction.OpenApp("youtube"))
        }
        // 3) WhatsApp खोलना
        if (has(t, whatsappWords)) return Route.Local(LocalAction.OpenApp("whatsapp"))
        // 4) दूसरे ऐप
        for ((key, words) in apps) {
            if (has(t, words) && has(t, openWords)) return Route.Local(LocalAction.OpenApp(key))
        }
        // 5) कॉल
        if (has(t, callWords)) {
            val digits = Regex("[0-9][0-9 ]{5,}").find(t)?.value?.replace(" ", "")
            val target = digits ?: t.split(Regex("\\s+"))
                .filter { it !in fillers }
                .joinToString(" ")
                .trim()
            if (target.isNotEmpty()) return Route.Local(LocalAction.Call(target))
            return Route.Local(LocalAction.Say("किसको कॉल करना है, नाम बताइए।"))
        }
        // 6) वॉल्यूम
        if (has(t, volUp)) return Route.Local(LocalAction.Volume(true))
        if (has(t, volDown)) return Route.Local(LocalAction.Volume(false))
        // 7) समय और तारीख
        if (has(t, listOf("time kya", "टाइम क्या", "samay", "समय", "kitne baje", "कितने बजे"))) {
            val now = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            return Route.Local(LocalAction.Say("अभी समय है $now"))
        }
        if (has(t, listOf("date kya", "तारीख", "tarikh", "aaj kya din", "आज कौन सा दिन"))) {
            val d = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date())
            return Route.Local(LocalAction.Say("आज $d है"))
        }
        // 8) नमस्ते
        val words = t.split(Regex("\\s+"))
        if (words.size <= 3 && has(t, listOf("hello", "hi", "hey", "namaste", "नमस्ते", "हेलो", "हाय"))) {
            return Route.Local(LocalAction.Say("नमस्ते! बोलिए, मैं सुन रहा हूँ।"))
        }
        // बाक़ी सब बड़े सवाल, सर्वर पर
        return Route.Server(raw)
    }
}
