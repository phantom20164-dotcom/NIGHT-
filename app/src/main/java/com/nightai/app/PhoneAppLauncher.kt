package com.nightai.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

class PhoneAppLauncher(private val context: Context) {

    fun openApp(appName: String): String {
        val query = appName.lowercase().trim()

        val apps = context.packageManager
            .getInstalledApplications(PackageManager.GET_META_DATA)

        val app = apps.firstOrNull {
            val label = context.packageManager
                .getApplicationLabel(it)
                .toString()
                .lowercase()

            label == query || label.contains(query)
        }

        if (app == null) {
            return "यह ऐप फोन में नहीं मिला।"
        }

        val intent = context.packageManager
            .getLaunchIntentForPackage(app.packageName)

        return if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            "${context.packageManager.getApplicationLabel(app)} खोल रहा हूँ।"
        } else {
            "इस ऐप को सीधे नहीं खोला जा सकता।"
        }
    }

    fun getInstalledApps(): List<String> {
        return context.packageManager
            .getInstalledApplications(PackageManager.GET_META_DATA)
            .filter {
                context.packageManager.getLaunchIntentForPackage(
                    it.packageName
                ) != null
            }
            .map {
                context.packageManager.getApplicationLabel(it).toString()
            }
            .sorted()
    }
}
