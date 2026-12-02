package com.nightai.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import org.json.JSONObject

data class Contact(val name: String, val number: String)

object DeviceActions {
    private const val DEFAULT_COUNTRY_CODE = "91"

    val AUTO = setOf("open_app", "open_youtube")

    fun resolveContact(ctx: Context, who: String): Contact? {
        val q = who.trim()
        if (q.isEmpty()) return null

        val cleaned = q.replace(Regex("[\\s\\-()]"), "")

        if (cleaned.matches(Regex("\\+?\\d{6,15}"))) {
            return Contact(cleaned, cleaned)
        }

        if (
            ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.READ_CONTACTS
            ) != PackageManager.PERMISSION_GRANTED
        ) return null

        ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$q%"),
            null
        )?.use { c ->
            if (c.moveToFirst()) {
                return Contact(
                    c.getString(0).orEmpty(),
                    c.getString(1).orEmpty()
                )
            }
        }

        return null
    }

    fun describe(ctx: Context, name: String, a: JSONObject): String =
        when (name) {
            "call_contact" -> {
                val who = a.optString("name_or_number")
                val c = resolveContact(ctx, who)
                if (c != null)
                    "कॉल करें: ${c.name} (${c.number})?"
                else
                    "कॉल करें: $who? (नंबर नहीं मिला, अनुमति जाँचें)"
            }

            "send_whatsapp" ->
                "WhatsApp संदेश तैयार करें${a.optString("to").let {
                    if (it.isBlank()) "" else " → $it"
                }}:\n“${a.optString("message")}”\n(भेजने का बटन आप खुद दबाएँगे)"

            "send_sms" ->
                "SMS तैयार करें → ${a.optString("to")}:\n“${a.optString("message")}”\n(भेजने का बटन आप खुद दबाएँगे)"

            "set_alarm" ->
                "अलार्म लगाएँ: %02d:%02d %s".format(
                    a.optInt("hour"),
                    a.optInt("minute"),
                    a.optString("label")
                )

            "youtube_comment" ->
                "YouTube वीडियो पर comment पोस्ट करें:\n“${a.optString("text")}”"

            "youtube_reply_comment" ->
                "YouTube comment का जवाब पोस्ट करें:\n“${a.optString("text")}”"

            "youtube_like_video" ->
                "YouTube वीडियो को like करें?"

            "instagram_reply_comment" ->
                "Instagram comment का जवाब पोस्ट करें:\n“${a.optString("message")}”"

            "instagram_publish_photo" ->
                "Instagram पर फोटो पोस्ट करें?\nCaption: “${a.optString("caption")}”"

            else -> name
        }

    fun run(ctx: Context, name: String, a: JSONObject): String =
        try {
            when (name) {
                "open_app" -> openApp(ctx, a.optString("app_name"))
                "call_contact" -> call(ctx, a.optString("name_or_number"))
                "send_whatsapp" -> whatsapp(
                    ctx,
                    a.optString("to"),
                    a.optString("message")
                )
                "send_sms" -> sms(
                    ctx,
                    a.optString("to"),
                    a.optString("message")
                )
                "open_youtube" -> youtube(ctx, a.optString("query"))
                "set_alarm" -> alarm(
                    ctx,
                    a.optInt("hour"),
                    a.optInt("minute"),
                    a.optString("label")
                )
                else -> "यह कार्रवाई अभी समर्थित नहीं है।"
            }
        } catch (e: Exception) {
            "कार्रवाई नहीं हो पाई: ${e.message ?: "अज्ञात त्रुटि"}"
        }

    private fun start(ctx: Context, i: Intent) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
    }

    private fun openApp(ctx: Context, name: String): String {
        val pm = ctx.packageManager
        val main = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)

        val apps = pm.queryIntentActivities(main, 0)
        val q = name.trim().lowercase()

        if (q.isEmpty()) return "ऐप का नाम नहीं मिला।"

        val match = apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase() == q
        } ?: apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(q)
        } ?: return "“$name” ऐप नहीं मिला।"

        val launch = pm.getLaunchIntentForPackage(
            match.activityInfo.packageName
        ) ?: return "“$name” खुल नहीं पाया।"

        start(ctx, launch)
        return "${match.loadLabel(pm)} खोल रहा हूँ।"
    }

    private fun call(ctx: Context, who: String): String {
        val c = resolveContact(ctx, who)
            ?: return "“$who” का नंबर नहीं मिला।"

        val granted = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val action = if (granted) Intent.ACTION_CALL else Intent.ACTION_DIAL

        start(
            ctx,
            Intent(action, Uri.fromParts("tel", c.number, null))
        )

        return if (granted)
            "${c.name} को कॉल लगा रहा हूँ।"
        else
            "डायलर खोल दिया है, कॉल बटन दबाएँ।"
    }

    private fun whatsapp(
        ctx: Context,
        to: String,
        message: String
    ): String {
        val c = if (to.isBlank()) null else resolveContact(ctx, to)

        if (c == null) {
            val share = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, message)

            start(ctx, Intent.createChooser(share, "भेजने का ऐप चुनें"))
            return "ऐप चुनने की स्क्रीन खोल दी है।"
        }

        var digits = c.number.filter { it.isDigit() }

        if (digits.length == 10) {
            digits = DEFAULT_COUNTRY_CODE + digits
        }

        start(
            ctx,
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
            )
        )

        return "WhatsApp में संदेश तैयार है; भेजने का बटन आप दबाएँ।"
    }

    private fun sms(
        ctx: Context,
        to: String,
        message: String
    ): String {
        val c = resolveContact(ctx, to)
            ?: return "“$to” का नंबर नहीं मिला।"

        start(
            ctx,
            Intent(
                Intent.ACTION_SENDTO,
                Uri.parse("smsto:${c.number}")
            ).putExtra("sms_body", message)
        )

        return "SMS तैयार है; भेजने का बटन आप दबाएँ।"
    }

    private fun youtube(ctx: Context, query: String): String {
        start(
            ctx,
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse(
                    "https://www.youtube.com/results?search_query=" +
                        Uri.encode(query)
                )
            )
        )

        return "YouTube पर “$query” खोल रहा हूँ।"
    }

    private fun alarm(
        ctx: Context,
        hour: Int,
        minute: Int,
        label: String
    ): String {
        if (hour !in 0..23 || minute !in 0..59) {
            return "समय सही नहीं है।"
        }

        val i = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(
                AlarmClock.EXTRA_MESSAGE,
                label.ifBlank { "NIGHT" }
            )
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)

        start(ctx, i)

        return "अलार्म %02d:%02d पर लगा दिया।".format(hour, minute)
    }
}
