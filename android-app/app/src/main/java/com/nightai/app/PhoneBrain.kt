
package com.nightai.app

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.Settings
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object PhoneBrain {

    private const val NEED_ACCESS =
        "यह करने के लिए Phone Control चालू करना होगा। NIGHT के circle पर double tap करें और 'Phone Control चालू करें' दबाएँ।"

    private val appAliases = mapOf(
        "यूट्यूब" to "youtube", "व्हाट्सएप" to "whatsapp", "वाट्सएप" to "whatsapp",
        "व्हाट्सऐप" to "whatsapp", "कैमरा" to "camera", "गैलरी" to "gallery",
        "फोटो" to "photos", "सेटिंग" to "settings", "सेटिंग्स" to "settings",
        "क्रोम" to "chrome", "गूगल" to "google", "इंस्टाग्राम" to "instagram",
        "फेसबुक" to "facebook", "कैलकुलेटर" to "calculator", "घड़ी" to "clock",
        "मैप्स" to "maps", "जीमेल" to "gmail", "टेलीग्राम" to "telegram",
        "म्यूजिक" to "music", "फोन" to "phone", "मैसेज" to "messages",
        "कॉन्टैक्ट्स" to "contacts", "स्पॉटिफाई" to "spotify", "पेटीएम" to "paytm"
    )

    private val jokes = listOf(
        "टीचर ने पूछा: सबसे तेज़ चीज़ क्या है? बच्चा बोला: मेरा रिज़ल्ट, आते ही सबको पता चल जाता है।",
        "मोबाइल बोला: मुझे चार्ज कर दो। मालिक बोला: पहले मेरा सब्र तो चार्ज होने दे।",
        "पापा: बेटा, पढ़ाई कर लो। बेटा: पापा, पढ़ाई तो Wi-Fi जैसी है, कभी आती है कभी जाती है।"
    )

    fun fallback(): String =
        "इस सवाल का जवाब मैं अभी ऑफलाइन नहीं दे सकता। मैं ऐप खोलना, कॉल, अलार्म, टाइमर, टॉर्च, volume, बैटरी, समय और screen पढ़ने-क्लिक करने जैसे काम कर सकता हूँ।"

    // ---------- मुख्य काम ----------

    fun handle(context: Context, message: String): String? {
        val raw = message.trim()
        if (raw.isEmpty()) return null

        val q = normalize(raw)
        val toks = words(q)
        val w = toks.toSet()
        val svc = NightAccessibilityService.instance
        val ctx: Context = svc ?: context

        // ----- नाम याद रखना -----
        if (has(q, "मेरा नाम क्या", "mera naam kya", "what is my name", "my name kya")) {
            val n = userName(context)
            return if (n.isBlank()) "आपने अभी तक अपना नाम नहीं बताया।" else "आपका नाम $n है।"
        }

        if (has(q, "mera naam", "मेरा नाम", "my name is")) {
            val i = toks.indexOfFirst { it == "naam" || it == "नाम" || it == "is" }
            val name = toks.getOrNull(i + 1)?.takeIf { it !in setOf("hai", "है", "h") }
            if (name != null) {
                val pretty = name.replaceFirstChar { it.titlecase() }
                prefs(context).edit().putString("user_name", pretty).apply()
                return "अच्छा लगा, $pretty! अब मैं आपका नाम याद रखूँगा।"
            }
        }

        // ----- सिस्टम बटन -----
        if (has(q, "screenshot", "स्क्रीनशॉट", "screen shot")) {
            val s = svc ?: return NEED_ACCESS
            return if (s.screenshot()) "स्क्रीनशॉट ले लिया।" else "इस फोन पर स्क्रीनशॉट नहीं लिया जा सका।"
        }

        if (has(q, "lock screen", "screen lock", "फोन लॉक", "स्क्रीन लॉक", "लॉक कर", "phone lock")) {
            val s = svc ?: return NEED_ACCESS
            return if (s.lockScreen()) "फोन लॉक कर दिया।" else "इस फोन पर लॉक नहीं किया जा सका।"
        }

        if (q == "home" || has(q, "home jao", "go home", "home screen", "होम स्क्रीन", "होम जाओ", "होम पर", "home par", "home pe")) {
            val s = svc ?: return NEED_ACCESS
            s.goHome()
            return "होम स्क्रीन पर आ गया।"
        }

        if (q == "back" || has(q, "go back", "back jao", "back karo", "पीछे जाओ", "पीछे चलो", "वापस जाओ", "wapas jao", "पीछे")) {
            val s = svc ?: return NEED_ACCESS
            s.goBack()
            return "पीछे आ गया।"
        }

        if (has(q, "recent", "रीसेंट", "multitask", "मल्टीटास्क")) {
            val s = svc ?: return NEED_ACCESS
            s.openRecents()
            return "हाल के ऐप दिखा रहा हूँ।"
        }

        if (has(q, "notification", "नोटिफिकेशन", "नोटिफ़िकेशन")) {
            val s = svc ?: return NEED_ACCESS
            s.openNotifications()
            return "नोटिफिकेशन खोल दिए।"
        }

        val scrollWord = has(q, "scroll", "स्क्रॉल")
        val dirWord = has(q, "neeche", "नीचे", "niche", "upar", "ऊपर", "oopar")
        val goWord = has(q, "jao", "जाओ", "karo", "करो", "dikhao", "दिखाओ")
        if (scrollWord || (dirWord && goWord)) {
            val s = svc ?: return NEED_ACCESS
            val up = has(q, "upar", "ऊपर", "oopar") || w.contains("up")
            return if (s.scroll(!up)) {
                if (up) "ऊपर स्क्रॉल किया।" else "नीचे स्क्रॉल किया।"
            } else {
                "इस स्क्रीन पर स्क्रॉल करने की जगह नहीं मिली।"
            }
        }

        // ----- टाइप करना -----
        for (k in listOf("type ", "likho ", "लिखो ", "likh do ", "लिख दो ")) {
            if (q.startsWith(k) && raw.length > k.length) {
                val s = svc ?: return NEED_ACCESS
                val text = raw.substring(k.length).trim()
                return if (s.typeText(text)) "लिख दिया।"
                else "लिखने की जगह नहीं मिली। पहले किसी लिखने वाले बॉक्स पर टैप करें।"
            }
        }

        // ----- क्लिक -----
        val clickWords = setOf("click", "tap", "press", "क्लिक", "दबाओ", "टैप")
        if (w.any { it in clickWords }) {
            val s = svc ?: return NEED_ACCESS
            val stop = clickWords + setOf(
                "on", "par", "पर", "karo", "kar", "do", "करो", "कर", "दो",
                "button", "बटन", "का", "ko", "को", "please"
            )
            val target = toks.filter { it !in stop }.joinToString(" ")
            if (target.isBlank()) return "बताइए किस चीज़ पर क्लिक करना है।"
            return if (s.clickText(target)) "“$target” पर क्लिक कर दिया।"
            else "स्क्रीन पर “$target” नहीं मिला।"
        }

        // ----- स्क्रीन पढ़ना -----
        val screenWord = has(q, "screen", "स्क्रीन")
        val readWord = has(q, "kya", "क्या", "padho", "पढ़ो", "पढ़", "read", "dekho", "देखो", "batao", "बताओ", "what")
        if (screenWord && readWord) {
            val s = svc ?: return NEED_ACCESS
            val app = s.currentAppName()
            val text = s.readScreen()
            return when {
                text.isBlank() && app.isBlank() -> "स्क्रीन पर पढ़ने लायक कुछ नहीं मिला।"
                text.isBlank() -> "अभी $app खुला है, पर लिखा हुआ कुछ नहीं मिला।"
                else -> "अभी $app खुला है। स्क्रीन पर ये दिख रहा है: $text"
            }
        }

        // ----- टॉर्च -----
        if (has(q, "torch", "टॉर्च", "flashlight", "फ्लैशलाइट", "flash light")) {
            val off = has(q, "off", "band", "बंद", "बन्द")
            return torch(ctx, !off)
        }

        // ----- volume -----
        if (has(q, "volume", "वॉल्यूम", "आवाज", "awaz", "awaaz")) {
            return volume(ctx, q, w)
        }

        // ----- बैटरी -----
        if (has(q, "battery", "बैटरी")) {
            val level = try {
                (ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager)
                    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            } catch (e: Exception) { -1 }
            return if (level in 0..100) "बैटरी $level% है।" else "बैटरी का स्तर पता नहीं चल पाया।"
        }

        // ----- Voice reminders -----
        if (has(q, "remind", "reminder", "याद दिला", "याद दिलाना", "रिमाइंडर", "याद रखना")) {

            val duration = Regex(
                "(\\d+)\\s*(minutes?|mins?|मिनट|घंटे|घंटा|hours?|hrs?)"
            ).find(q)
                ?: return "कितनी देर बाद याद दिलाऊँ? उदाहरण: 10 मिनट बाद पानी पीने की याद दिलाना।"

            val amount = duration.groupValues[1].toLongOrNull()
                ?: return "समय समझ नहीं आया। कृपया मिनट या घंटे बताइए।"

            val unit = duration.groupValues[2]

            val minutes = if (
                unit.startsWith("घंट") ||
                unit.startsWith("hour") ||
                unit.startsWith("hr")
            ) {
                amount * 60L
            } else {
                amount
            }

            if (minutes <= 0L || minutes > 10080L) {
                return "कृपया 1 मिनट से 7 दिन के बीच का समय बताइए।"
            }

            val reminderText = raw.lowercase(Locale.ROOT)
                .replace(
                    Regex("(\\d+)\\s*(minutes?|mins?|मिनट|घंटे|घंटा|hours?|hrs?)"),
                    " "
                )
                .replace(
                    Regex("\\b(remind me|reminder|remind|in|after|please|to)\\b"),
                    " "
                )
                .replace("याद दिला देना", " ")
                .replace("याद दिलाना", " ")
                .replace("याद दिलाओ", " ")
                .replace("याद दिला", " ")
                .replace(
                    Regex("(मुझे|बाद|में|की|कि|करना|दिलाना)"),
                    " "
                )
                .replace(Regex("\\s+"), " ")
                .trim()
                .takeIf { it.isNotBlank() }

            if (reminderText == null) {
                return "किस बात की याद दिलाऊँ? उदाहरण: 10 मिनट बाद पानी पीने की याद दिलाना।"
            }

            val id = (System.currentTimeMillis() % Int.MAX_VALUE)
                .toInt()
                .coerceAtLeast(1)

            val scheduled = NightReminderScheduler.scheduleAfterMinutes(
                context = ctx,
                reminderId = id,
                title = "NIGHT AI Reminder",
                message = reminderText,
                minutes = minutes
            )

            return if (scheduled) {
                "ठीक है। मैं $minutes मिनट बाद याद दिलाऊँगा: $reminderText"
            } else {
                "Reminder सेट नहीं हो पाया। कृपया दोबारा कोशिश करें।"
            }
        }

        // ----- timer -----
        if (has(q, "timer", "टाइमर")) {
            val m = Regex("(\\d+)\\s*(minute|min|मिनट|second|sec|सेकंड|सेकेंड|घंटे|घंटा|hour|ghante)").find(q)
                ?: return "बताइए कितने मिनट का टाइमर लगाना है।"
            val n = m.groupValues[1].toInt()
            val unit = m.groupValues[2]
            val seconds = when (unit) {
                "second", "sec", "सेकंड", "सेकेंड" -> n
                "घंटे", "घंटा", "hour", "ghante" -> n * 3600
                else -> n * 60
            }
            return try {
                val i = Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                    .putExtra(AlarmClock.EXTRA_MESSAGE, "NIGHT")
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
                "$n ${if (seconds % 60 != 0 && seconds < 60) "सेकंड" else if (seconds >= 3600 && unit in setOf("घंटे", "घंटा", "hour", "ghante")) "घंटे" else "मिनट"} का टाइमर लगा दिया।"
            } catch (e: Exception) {
                "टाइमर नहीं लग पाया।"
            }
        }

        // ----- alarm -----
        if (has(q, "alarm", "अलार्म")) {
            val t = parseAlarm(q, w)
                ?: return "बताइए अलार्म कितने बजे लगाना है, जैसे: सुबह 6 बजे अलार्म लगाओ।"
            return DeviceActions.run(
                ctx, "set_alarm",
                JSONObject().put("hour", t.first).put("minute", t.second).put("label", "NIGHT")
            )
        }

        // ----- कॉल -----
        val callWords = setOf("call", "कॉल", "काल", "dial")
        if (w.any { it in callWords } || has(q, "फोन लगा", "phone laga", "फोन मिला")) {
            val stop = callWords + setOf(
                "karo", "kar", "do", "करो", "कर", "दो", "को", "ko", "लगाओ", "लगा",
                "फोन", "phone", "please", "मुझे", "mujhe", "ek", "एक", "मिलाओ", "मिला", "laga", "lagao"
            )
            val who = toks.filter { it !in stop }.joinToString(" ")
            if (who.isBlank()) return "बताइए किसे कॉल करना है।"
            return DeviceActions.run(ctx, "call_contact", JSONObject().put("name_or_number", who))
        }

        // ----- Wi-Fi / Bluetooth -----
        if (has(q, "wifi", "wi-fi", "वाईफाई", "वाई-फाई", "वाईफ़ाई")) {
            return openSettings(ctx, Settings.ACTION_WIFI_SETTINGS, "Wi-Fi की सेटिंग खोल दी है। Android खुद से ON/OFF नहीं देता, वहाँ से बदल लीजिए।")
        }

        if (has(q, "bluetooth", "ब्लूटूथ")) {
            return openSettings(ctx, Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth की सेटिंग खोल दी है। वहाँ से ON/OFF कर लीजिए।")
        }

        // ----- समय / तारीख -----
        if (w.contains("time") || w.contains("टाइम") || w.contains("समय") ||
            has(q, "कितने बजे", "kitne baje")
        ) {
            val t = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            return "अभी $t हो रहे हैं।"
        }

        if (has(q, "date", "तारीख", "tarikh", "आज कौन सा दिन", "aaj kaun sa din") ||
            ((has(q, "din", "दिन")) && has(q, "aaj", "आज", "today"))
        ) {
            val d = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
            return "आज $d है।"
        }

        // ----- ऐप खोलना -----
        extractAppName(w, toks)?.let { name ->
            return DeviceActions.run(ctx, "open_app", JSONObject().put("app_name", name))
        }

        // ----- बातचीत -----
        val name = userName(context)
        val who = if (name.isBlank()) "" else ", $name"

        if (w.any { it in setOf("hi", "hello", "hey", "hii", "helo", "नमस्ते", "नमस्कार", "हेलो", "हैलो", "हाय") } && w.size <= 4) {
            return "नमस्ते$who! मैं NIGHT हूँ। बताइए, क्या करना है?"
        }

        if (has(q, "kaise ho", "कैसे हो", "कैसी हो", "how are you", "kya haal", "क्या हाल")) {
            return "मैं बिल्कुल ठीक हूँ और आपके हुक्म का इंतज़ार कर रहा हूँ$who। आप कैसे हैं?"
        }

        if (has(q, "tumhara naam", "तुम्हारा नाम", "your name", "who are you", "tum kaun", "तुम कौन", "aap kaun", "आप कौन")) {
            return "मेरा नाम NIGHT है। मैं आपका फोन असिस्टेंट हूँ और आपके फोन पर ही काम करता हूँ।"
        }

        if (has(q, "thank", "धन्यवाद", "शुक्रिया", "shukriya", "dhanyavad")) {
            return "आपका स्वागत है$who! और कुछ चाहिए तो बोलिए।"
        }

        if (has(q, "good morning", "सुप्रभात", "suprabhat")) return "सुप्रभात$who! आपका दिन शानदार रहे।"
        if (has(q, "good night", "शुभ रात्रि", "shubh ratri")) return "शुभ रात्रि$who! आराम से सोइए।"
        if (has(q, "bye", "अलविदा", "alvida")) return "ठीक है$who, जब भी ज़रूरत हो मुझे बुला लीजिएगा।"

        if (has(q, "joke", "चुटकुला", "chutkula", "jok")) return jokes.random()

        if (has(q, "bore", "बोर")) {
            return "चलिए कुछ करते हैं। मैं कोई चुटकुला सुना सकता हूँ, या आपका पसंदीदा ऐप खोल सकता हूँ। क्या चाहिए?"
        }

        if (has(q, "kya kar sakte", "क्या कर सकते", "what can you do", "madad", "मदद", "help")) {
            return "मैं ये कर सकता हूँ: ऐप खोलना, कॉल करना, अलार्म और टाइमर लगाना, Reminder, टॉर्च, volume, बैटरी, समय-तारीख बताना। Phone Control चालू हो तो screen पढ़ना, क्लिक, scroll, लिखना, back, home और screenshot भी।"
        }

        // NIGHT Offline Conversation Brain
        val brainReply = OfflineBrain.reply(raw)

        if (brainReply != null) {
            return brainReply
        }

        return null
    }

    // ---------- सहायक फंक्शन ----------

    private fun prefs(c: Context) =
        c.getSharedPreferences("night_offline_memory", Context.MODE_PRIVATE)

    private fun userName(c: Context): String =
        prefs(c).getString("user_name", "").orEmpty()

    private fun normalize(s: String): String {
        val sb = StringBuilder()
        for (ch in s.lowercase(Locale.ROOT)) {
            sb.append(
                when (ch) {
                    in '०'..'९' -> '0' + (ch - '०')
                    ',', '!', '?', '।', '"' -> ' '
                    else -> ch
                }
            )
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun words(q: String): List<String> =
        q.split(" ").filter { it.isNotBlank() }

    private fun has(q: String, vararg parts: String): Boolean =
        parts.any { q.contains(it) }

    private fun openSettings(ctx: Context, action: String, reply: String): String =
        try {
            ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            reply
        } catch (e: Exception) {
            "सेटिंग खुल नहीं पाई।"
        }

    private fun torch(ctx: Context, on: Boolean): String =
        try {
            val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (id == null) {
                "इस फोन में टॉर्च नहीं मिली।"
            } else {
                cm.setTorchMode(id, on)
                if (on) "टॉर्च चालू कर दी।" else "टॉर्च बंद कर दी।"
            }
        } catch (e: Exception) {
            "टॉर्च नहीं चल पाई।"
        }

    private fun volume(ctx: Context, q: String, w: Set<String>): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        val up = w.any {
            it in setOf("badhao", "बढ़ाओ", "बढ़ा", "up", "increase", "zyada", "ज्यादा", "ज़्यादा", "tez", "तेज")
        }

        val down = w.any {
            it in setOf("kam", "कम", "down", "decrease", "ghatao", "घटाओ", "धीमा", "dheema")
        }

        return when {
            has(q, "mute", "म्यूट", "silent") -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                "आवाज़ बंद कर दी।"
            }
            up -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                "आवाज़ बढ़ा दी।"
            }
            down -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                "आवाज़ कम कर दी।"
            }
            else -> "बताइए आवाज़ बढ़ानी है या कम करनी है?"
        }
    }

    private fun parseAlarm(q: String, w: Set<String>): Pair<Int, Int>? {
        val m = Regex("(\\d{1,2})(?:[:.](\\d{2}))?").find(q) ?: return null
        var h = m.groupValues[1].toInt()
        val min = m.groupValues[2].ifEmpty { "0" }.toInt()

        val pm = w.contains("pm") ||
            w.any { it in setOf("शाम", "रात", "दोपहर", "sham", "raat", "dopahar") }

        val am = w.contains("am") || w.any { it in setOf("सुबह", "subah") }

        if (pm && h < 12) h += 12
        if (am && h == 12) h = 0

        if (h !in 0..23 || min !in 0..59) return null
        return h to min
    }

    private fun extractAppName(w: Set<String>, toks: List<String>): String? {
        val triggers = listOf("open", "launch", "start", "kholo", "खोलो", "खोल", "खोलिए", "ओपन", "chalu", "चालू")
        if (toks.none { t -> triggers.any { t.contains(it) } }) return null

        val stop = setOf(
            "open", "launch", "start", "kholo", "खोलो", "खोल", "खोलिए", "खोलना", "ओपन",
            "chalu", "चालू", "karo", "kar", "do", "करो", "कर", "दो", "app", "ऐप", "एप",
            "please", "जी", "mujhe", "मुझे", "ko", "को", "me", "में", "jao", "जाओ", "जा"
        )

        val name = toks.filter { it !in stop }.joinToString(" ").trim()
        if (name.isBlank()) return null

        return appAliases[name]
            ?: toks.filter { it !in stop }.joinToString(" ") { appAliases[it] ?: it }
    }
}

