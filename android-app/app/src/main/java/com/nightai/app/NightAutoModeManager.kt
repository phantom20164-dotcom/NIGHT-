package com.nightai.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class NightAutoModeStatus(
    val selectedMode: NightAIMode,
    val activeSource: NightActiveSource,
    val internetAvailable: Boolean,
    val offlineReady: Boolean
)

class NightAutoModeManager(
    private val networkManager: NightNetworkManager,
    private val offlineEngine: NightOfflineEngine,
    private val hybridEngine: NightHybridEngine,
    private val onStatusChanged: (NightAutoModeStatus) -> Unit = {}
) {

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default
    )

    private var monitorJob: Job? = null

    @Volatile
    private var selectedMode = NightAIMode.AUTO

    fun setMode(mode: NightAIMode) {
        selectedMode = mode
        hybridEngine.setMode(mode)
        publishStatus()
    }

    fun getMode(): NightAIMode {
        return selectedMode
    }

    fun startMonitoring(intervalMillis: Long = 5000L) {
        if (monitorJob?.isActive == true) return

        monitorJob = scope.launch {
            while (isActive) {
                publishStatus()
                delay(intervalMillis.coerceAtLeast(1000L))
            }
        }
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
    }

    private fun publishStatus() {
        val internetAvailable =
            networkManager.isInternetAvailable()

        val offlineReady =
            offlineEngine.isReady()

        val activeSource = when (selectedMode) {
            NightAIMode.ONLINE -> {
                if (internetAvailable) {
                    NightActiveSource.ONLINE
                } else {
                    NightActiveSource.NONE
                }
            }

            NightAIMode.OFFLINE -> {
                if (offlineReady) {
                    NightActiveSource.OFFLINE
                } else {
                    NightActiveSource.NONE
                }
            }

            NightAIMode.AUTO -> {
                when {
                    internetAvailable -> NightActiveSource.ONLINE
                    offlineReady -> NightActiveSource.OFFLINE
                    else -> NightActiveSource.NONE
                }
            }
        }

        onStatusChanged(
            NightAutoModeStatus(
                selectedMode = selectedMode,
                activeSource = activeSource,
                internetAvailable = internetAvailable,
                offlineReady = offlineReady
            )
        )
    }

    fun shutdown() {
        stopMonitoring()
        scope.cancel()
    }
}

