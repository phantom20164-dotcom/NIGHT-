
package com.nightai.app

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class NightSystemStatus(
    val availableRamBytes: Long,
    val totalRamBytes: Long,
    val availableStorageBytes: Long,
    val internetAvailable: Boolean,
    val offlineAIReady: Boolean,
    val memoryLow: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

class NightSystemMonitor(context: Context) {

    private val appContext = context.applicationContext

    private val deviceScanner =
        NightDeviceScanner(appContext)

    private val networkManager =
        NightNetworkManager(appContext)

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default
    )

    private var monitorJob: Job? = null

    fun getCurrentStatus(
        offlineEngine: NightOfflineEngine? = null
    ): NightSystemStatus {

        val device = deviceScanner.scanDevice()

        return NightSystemStatus(
            availableRamBytes = device.availableRamBytes,
            totalRamBytes = device.totalRamBytes,
            availableStorageBytes =
                device.availableStorageBytes,
            internetAvailable =
                networkManager.isInternetAvailable(),
            offlineAIReady =
                offlineEngine?.isReady() ?: false,
            memoryLow = device.lowMemory
        )
    }

    fun startMonitoring(
        offlineEngine: NightOfflineEngine? = null,
        intervalMillis: Long = 10000L,
        onUpdate: (NightSystemStatus) -> Unit
    ) {
        if (monitorJob?.isActive == true) return

        monitorJob = scope.launch {
            while (isActive) {
                val status = getCurrentStatus(offlineEngine)

                launch(Dispatchers.Main) {
                    onUpdate(status)
                }

                delay(intervalMillis.coerceAtLeast(2000L))
            }
        }
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
    }

    fun shutdown() {
        stopMonitoring()
        scope.cancel()
    }
}
