package com.nightai.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract

/** Call lagana, contact dhundhna aur app kholna. */
class NightPhoneActions(private val context: Context) {

    val openWords = listOf("खोलो", "खोल", "ओपन", "चालू करो", "चलाओ", "open", "kholo", "khol")

    private val aliases = mapOf(
        "यूट्यूब" to "youtube", "यू ट्यूब" to "youtube",
        "व्हाट्सएप" to "whatsapp", "व्हाट्सऐप" to "whatsapp", "वॉट्सऐप" to "whatsapp", "वाट्सएप" to "whatsapp",
        "इंस्टाग्राम" to "instagram", "इंस्टा" to "instagram",
        "कैमरा" to "camera", "गैलरी" to "gallery", "फोटो" to "photos",
        "सेटिंग" to "settings", "सेटिंग्स" to "settings",
        "क्रोम" to "chrome", "गूगल" to "google", "मैप्स" to "maps", "मैप" to "maps",
        "फोन" to "phone", "कैलकुलेटर" to "calculator", "घड़ी" to "clock",
        "स्पॉटिफाई" to "spotify", "टेलीग्राम" to "telegram", "फेसबुक" to "facebook"
    )

    private val contactAliases = mapOf(
        "मम्मी" to listOf("mummy", "mom", "maa", "mother", "mama"),
        "माँ" to listOf("mummy", "mom", "maa", "mother"),
        "मां" to listOf("mummy", "mom", "maa", "mother"),
        "पापा" to listOf("papa", "dad", "father", "pappa"),
        "भाई" to listOf("bhai", "brother", "bro"),
        "दीदी" to listOf("didi", "sister", "sis"),
        "बहन" to listOf("behen", "bahan", "sister", "sis")
    )

    // ---------------- call ----------------

    private fun toAsciiDigits(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            if (ch in '०'..'९') sb.append(('0'.code + (ch - '०')).toChar()) else sb.append(ch)
        }
        return sb.toString()
    }

    private fun hasPerm(p: String): Boolean =
        context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    fun doCall(t: String): String {
        val digits = toAsciiDigits(t).filter { it.isDigit() }
        var number: String? = if (digits.length >= 7) digits else null

        if (number == null) {
            val m = Regex("(.+?) को (?:कॉल|फोन|call)").find(t)
                ?: Regex("(?:कॉल|call|फोन) (.+)").find(t)
            val stop = setOf("करो", "लगाओ", "मुझे", "please", "plz", "एक", "कर", "दो", "लगा")
            val name = (m?.groupValues?.get(1) ?: "")
                .split(" ")
                .filter { it.isNotBlank() && it !in stop }
                .joinToString(" ")
            if (name.isBlank()) return "किसे कॉल करूँ? नाम या नंबर बोलो।"
            if (!hasPerm(Manifest.permission.READ_CONTACTS)) return "संपर्क देखने की अनुमति दो, फिर कॉल लगाऊँगा।"
            number = findContact(name)
            if (number == null) return "संपर्क में \"$name\" नहीं मिला।"
        }

        val canCall = hasPerm(Manifest.permission.CALL_PHONE)
        return try {
            val i = Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:$number"))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
            if (canCall) "कॉल लगा रहा हूँ।" else "नंबर डायल स्क्रीन पर खोल दिया है।"
        } catch (e: Exception) {
            "कॉल नहीं लग पाई।"
        }
    }

    private fun findContact(name: String): String? {
        val cands = ArrayList<String>()
        cands.add(name)
        for ((k, v) in contactAliases) {
            if (name.contains(NightData.norm(k))) cands.addAll(v)
        }
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null, null, null
        ) ?: return null
        cursor.use {
            while (it.moveToNext()) {
                val n = NightData.norm(it.getString(0) ?: "")
                if (cands.any { k -> n.contains(NightData.norm(k)) }) return it.getString(1)
            }
        }
        return null
    }

    // ---------------- app kholna ----------------

    fun openApp(spoken: String): String {
        var name = NightData.norm(spoken)
        for (w in openWords) name = name.replace(NightData.norm(w), " ")
        name = name.trim()
        if (name.isBlank()) return "कौन सा ऐप खोलूँ?"

        var key = name
        for ((hi, en) in aliases) {
            if (name.contains(NightData.norm(hi))) { key = en; break }
        }

        val pm = context.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val match = pm.queryIntentActivities(query, 0).firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(key)
        }
        val launch = match?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
        return if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            "ठीक है, खोल रहा हूँ।"
        } else {
            "मुझे \"$name\" नाम का ऐप नहीं मिला।"
        }
    }
}
