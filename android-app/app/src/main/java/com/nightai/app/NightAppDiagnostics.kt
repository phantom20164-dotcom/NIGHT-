
package com.nightai.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat

data class NightDiagnosticItem(
    val name: String,
    val available: Boolean,
    val details: String
)

data class NightDiagnosticReport(
    val appVersion: String,
    val androidVersion: String,
    val deviceModel: String,
    val checks: List<NightDiagnosticItem>,
    val checkedAt: Long = System.currentTimeMillis()
)

class NightAppDiagnostics(context: Context) {

    private val appContext = context.applicationContext

    fun runDiagnostics(): NightDiagnosticReport {
        val checks = listOf(
            checkNetwork(),
            checkStorage(),
            checkMicrophonePermission(),
            checkInternetPermission(),
            checkAppStorage()
        )

        return NightDiagnosticReport(
            appVersion = getAppVersion(),
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            checks = checks
        )
    }

    private fun checkNetwork(): NightDiagnosticItem {
        val networkManager = NightNetworkManager(appContext)
        val status = networkManager.getNetworkStatus()

        return NightDiagnosticItem(
            name = "Network",
            available = status.hasInternetCapability,
            details = networkManager.getNetworkDescription()
        )
    }

    private fun checkStorage(): NightDiagnosticItem {
        return try {
            val stat = StatFs(appContext.filesDir.absolutePath)
            val availableBytes =
                stat.availableBlocksLong * stat.blockSizeLong

            NightDiagnosticItem(
                name = "Storage",
                available = availableBytes > 0,
                details = "Available: ${availableBytes / (1024 * 1024)} MB"
            )
        } catch (_: Exception) {
            NightDiagnosticItem(
                "Storage",
                false,
                "Storage information unavailable"
            )
        }
    }

    private fun checkMicrophonePermission(): NightDiagnosticItem {
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        return NightDiagnosticItem(
            name = "Microphone Permission",
            available = granted,
            details = if (granted) {
                "Microphone permission granted"
            } else {
                "Microphone permission required for voice chat"
            }
        )
    }

    private fun checkInternetPermission(): NightDiagnosticItem {
        val granted = appContext.packageManager.checkPermission(
            Manifest.permission.INTERNET,
            appContext.packageName
        ) == PackageManager.PERMISSION_GRANTED

        return NightDiagnosticItem(
            name = "Internet Permission",
            available = granted,
            details = if (granted) {
                "Internet permission declared"
            } else {
                "Internet permission missing from manifest"
            }
        )
    }

    private fun checkAppStorage(): NightDiagnosticItem {
        val available = appContext.filesDir.exists() ||
                appContext.filesDir.mkdirs()

        return NightDiagnosticItem(
            name = "App Storage",
            available = available,
            details = if (available) {
                "App storage is accessible"
            } else {
                "App storage is unavailable"
            }
        )
    }

    private fun getAppVersion(): String {
        return try {
            val info = appContext.packageManager.getPackageInfo(
                appContext.packageName,
                0
            )
            info.versionName ?: "Unknown"
        } catch (_: Exception) {
            "Unknown"
        }
    }
}
