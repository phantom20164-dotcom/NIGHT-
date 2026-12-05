package com.nightai.app

import android.content.Context
import android.content.Intent
import android.net.Uri

object AppLauncher {

    fun openApp(ctx: Context, pkg: String, fallbackUrl: String? = null): Boolean {
        return try {
            val intent = ctx.packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(intent)
                true
            } else if (fallbackUrl != null) {
                val i = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
                true
            } else false
        } catch (e: Exception) {
            false
        }
    }

    fun openYoutube(ctx: Context, query: String? = null): Boolean {
        val url = if (query.isNullOrBlank()) "https://www.youtube.com"
        else "https://www.youtube.com/results?search_query=" + Uri.encode(query)
        return try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            i.setPackage("com.google.android.youtube")
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            true
        } catch (e: Exception) {
            openApp(ctx, "com.google.android.youtube", url)
        }
    }
}
