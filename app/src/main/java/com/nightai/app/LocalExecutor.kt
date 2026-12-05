package com.nightai.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.provider.ContactsContract

object LocalExecutor {

    private val packages = mapOf(
        "youtube" to "com.google.android.youtube",
        "whatsapp" to "com.whatsapp",
        "chrome" to "com.android.chrome",
        "camera" to "",
        "settings" to "com.android.settings",
        "maps" to "com.google.android.apps.maps"
    )

    /** बोलने के लिए जवाब का टेक्स्ट लौटाता है। */
    fun run(ctx: Context, a: LocalAction, readWhatsApp: () -> String?): String {
        return try {
            when (a) {
                is LocalAction.Say -> a.text
                is LocalAction.OpenApp -> openApp(ctx, a.appKey)
                is LocalAction.YoutubeSearch -> {
                    if (AppLauncher.openYoutube(ctx, a.query)) "YouTube पर ${a.query} खोल रहा हूँ"
                    else "YouTube नहीं खुल पाया"
                }
                is LocalAction.Volume -> {
                    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    am.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        if (a.up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI
                    )
                    if (a.up) "आवाज़ बढ़ा दी" else "आवाज़ कम कर दी"
                }
                is LocalAction.ReadWhatsApp ->
                    readWhatsApp() ?: "WhatsApp के मैसेज नहीं मिले। Accessibility चालू है या नहीं देखिए।"
                is LocalAction.Call -> call(ctx, a.target)
            }
        } catch (e: Exception) {
            "यह काम नहीं हो पाया"
        }
    }

    private fun openApp(ctx: Context, key: String): String {
        if (key == "camera") {
            val i = Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            return "कैमरा खोल दिया"
        }
        val pkg = packages[key] ?: return "यह ऐप मुझे नहीं मिला"
        return if (AppLauncher.openApp(ctx, pkg, if (key == "youtube") "https://www.youtube.com" else null))
            "$key खोल दिया" else "$key नहीं खुल पाया"
    }

    private fun call(ctx: Context, target: String): String {
        var number = if (target.all { it.isDigit() || it == '+' }) target else null
        if (number == null) {
            if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED)
                return "Contacts की अनुमति दीजिए, फिर नाम से कॉल कर पाऊँगा"
            number = findNumber(ctx, target) ?: return "$target नाम का संपर्क नहीं मिला"
        }
        val canCall = ctx.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val i = Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:$number"))
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return "$target को कॉल लगा रहा हूँ"
    }

    private fun findNumber(ctx: Context, name: String): String? {
        val c = ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
            arrayOf("%$name%"), null
        ) ?: return null
        c.use { if (it.moveToFirst()) return it.getString(0) }
        return null
    }
}
