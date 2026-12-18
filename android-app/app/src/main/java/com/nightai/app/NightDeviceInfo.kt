
package com.nightai.app

import android.content.Context
import android.app.ActivityManager
import android.os.Build
import android.os.Environment
import android.os.StatFs

data class NightDeviceReport(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkVersion: Int,
    val processorArchitecture: String,
    val availableRamMB: Long,
    val totalRamMB: Long,
    val availableStorageMB: Long,
    val totalStorageMB: Long,
    val isLowRamDevice: Boolean
)

class NightDeviceInfo(context: Context) {

    private val appContext = context.applicationContext

    fun getDeviceReport(): NightDeviceReport {

        val activityManager =
            appContext.getSystemService(
                Context.ACTIVITY_SERVICE
            ) as ActivityManager

        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        val stat = StatFs(
            appContext.filesDir.absolutePath
        )

        val availableStorage =
            stat.availableBlocksLong * stat.blockSizeLong

        val totalStorage =
            stat.blockCountLong * stat.blockSizeLong

        return NightDeviceReport(
            manufacturer = Build.MANUFACTURER ?: "Unknown",
            model = Build.MODEL ?: "Unknown",
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkVersion = Build.VERSION.SDK_INT,
            processorArchitecture =
                Build.SUPPORTED_ABIS.joinToString(", "),
            availableRamMB =
                memoryInfo.availMem / (1024 * 1024),
            totalRamMB =
                memoryInfo.totalMem / (1024 * 1024),
            availableStorageMB =
                availableStorage / (1024 * 1024),
            totalStorageMB =
                totalStorage / (1024 * 1024),
            isLowRamDevice =
                activityManager.isLowRamDevice
        )
    }

    fun buildDeviceSummary(): String {
        val report = getDeviceReport()

        return """
            NIGHT AI DEVICE REPORT

            Manufacturer: ${report.manufacturer}
            Model: ${report.model}
            Android: ${report.androidVersion}
            SDK: ${report.sdkVersion}
            Processor: ${report.processorArchitecture}

            Available RAM: ${report.availableRamMB} MB
            Total RAM: ${report.totalRamMB} MB

            Available Storage: ${report.availableStorageMB} MB
            Total Storage: ${report.totalStorageMB} MB

            Low RAM Device: ${report.isLowRamDevice}
        """.trimIndent()
    }

    fun canRunBasicOfflineTasks(): Boolean {
        val report = getDeviceReport()

        return report.availableRamMB >= 512 &&
                report.availableStorageMB >= 500
    }

    fun getDeviceCapability(): String {
        val report = getDeviceReport()

        return when {
            report.availableRamMB >= 4096 ->
                "Suitable for testing larger local AI workloads."

            report.availableRamMB >= 2048 ->
                "Suitable for lightweight local AI workloads."

            report.availableRamMB >= 1024 ->
                "Limited memory. Prefer smaller local models."

            else ->
                "Very limited memory. Use lightweight features."
        }
    }
}
