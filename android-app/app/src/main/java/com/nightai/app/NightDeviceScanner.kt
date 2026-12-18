
package com.nightai.app

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs

data class NightDeviceScanResult(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkVersion: Int,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val lowMemory: Boolean,
    val totalStorageBytes: Long,
    val availableStorageBytes: Long,
    val scanSuccessful: Boolean,
    val error: String? = null
)

class NightDeviceScanner(context: Context) {

    private val appContext = context.applicationContext

    fun scanDevice(): NightDeviceScanResult {
        return try {
            val activityManager =
                appContext.getSystemService(
                    Context.ACTIVITY_SERVICE
                ) as ActivityManager

            val memoryInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memoryInfo)

            val storage = StatFs(
                Environment.getDataDirectory().absolutePath
            )

            val totalStorage =
                storage.blockCountLong * storage.blockSizeLong

            val availableStorage =
                storage.availableBlocksLong * storage.blockSizeLong

            NightDeviceScanResult(
                manufacturer = Build.MANUFACTURER.orEmpty(),
                model = Build.MODEL.orEmpty(),
                androidVersion = Build.VERSION.RELEASE.orEmpty(),
                sdkVersion = Build.VERSION.SDK_INT,
                totalRamBytes = memoryInfo.totalMem,
                availableRamBytes = memoryInfo.availMem,
                lowMemory = memoryInfo.lowMemory,
                totalStorageBytes = totalStorage,
                availableStorageBytes = availableStorage,
                scanSuccessful = true
            )

        } catch (exception: Exception) {
            NightDeviceScanResult(
                manufacturer = "",
                model = "",
                androidVersion = "",
                sdkVersion = Build.VERSION.SDK_INT,
                totalRamBytes = 0L,
                availableRamBytes = 0L,
                lowMemory = false,
                totalStorageBytes = 0L,
                availableStorageBytes = 0L,
                scanSuccessful = false,
                error = exception.message
                    ?: "Device scan failed."
            )
        }
    }

    fun formatStorage(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"

        val gb = bytes / (1024.0 * 1024.0 * 1024.0)

        return if (gb >= 1.0) {
            String.format("%.2f GB", gb)
        } else {
            val mb = bytes / (1024.0 * 1024.0)
            String.format("%.2f MB", mb)
        }
    }

    fun isMemoryLow(): Boolean {
        val activityManager =
            appContext.getSystemService(
                Context.ACTIVITY_SERVICE
            ) as ActivityManager

        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        return memoryInfo.lowMemory
    }

    fun getAvailableStorageBytes(): Long {
        return try {
            val storage = StatFs(
                Environment.getDataDirectory().absolutePath
            )

            storage.availableBlocksLong * storage.blockSizeLong
        } catch (_: Exception) {
            0L
        }
    }
}
