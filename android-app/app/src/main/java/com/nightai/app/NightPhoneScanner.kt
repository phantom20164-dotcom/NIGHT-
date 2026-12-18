
package com.nightai.app

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

data class NightScannedApp(
    val appName: String,
    val packageName: String,
    val isSystemApp: Boolean,
    val isEnabled: Boolean
)

data class NightPhoneScanResult(
    val apps: List<NightScannedApp>,
    val totalApps: Int,
    val enabledApps: Int,
    val systemApps: Int,
    val scanSuccessful: Boolean,
    val error: String? = null
)

class NightPhoneScanner(context: Context) {

    private val appContext = context.applicationContext
    private val packageManager: PackageManager =
        appContext.packageManager

    fun scanInstalledLaunchableApps(): NightPhoneScanResult {
        return try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            val activities =
                packageManager.queryIntentActivities(intent, 0)

            val apps = activities
                .mapNotNull { resolveInfo ->
                    val appInfo = resolveInfo.activityInfo?.applicationInfo
                        ?: return@mapNotNull null

                    val packageName = appInfo.packageName
                    val label = resolveInfo.loadLabel(packageManager)
                        ?.toString()
                        ?.trim()
                        .orEmpty()

                    if (packageName.isBlank()) {
                        return@mapNotNull null
                    }

                    NightScannedApp(
                        appName = label.ifBlank { packageName },
                        packageName = packageName,
                        isSystemApp = isSystemApplication(appInfo),
                        isEnabled = appInfo.enabled
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.appName.lowercase() }

            NightPhoneScanResult(
                apps = apps,
                totalApps = apps.size,
                enabledApps = apps.count { it.isEnabled },
                systemApps = apps.count { it.isSystemApp },
                scanSuccessful = true
            )

        } catch (exception: Exception) {
            NightPhoneScanResult(
                apps = emptyList(),
                totalApps = 0,
                enabledApps = 0,
                systemApps = 0,
                scanSuccessful = false,
                error = exception.message
                    ?: "Phone app scan failed."
            )
        }
    }

    fun findApp(packageName: String): NightScannedApp? {
        if (packageName.isBlank()) return null

        return scanInstalledLaunchableApps()
            .apps
            .firstOrNull { it.packageName == packageName }
    }

    fun launchApp(packageName: String): Boolean {
        if (packageName.isBlank()) return false

        return try {
            val launchIntent =
                packageManager.getLaunchIntentForPackage(packageName)
                    ?: return false

            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(launchIntent)
            true

        } catch (_: Exception) {
            false
        }
    }

    private fun isSystemApplication(
        appInfo: ApplicationInfo
    ): Boolean {
        return (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    }
}
