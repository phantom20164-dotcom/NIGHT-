
package com.nightai.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest

enum class NightConnectionType {
    WIFI,
    MOBILE,
    ETHERNET,
    NONE,
    UNKNOWN
}

data class NightNetworkStatus(
    val isConnected: Boolean,
    val hasInternetCapability: Boolean,
    val connectionType: NightConnectionType
)

class NightNetworkManager(context: Context) {

    private val appContext = context.applicationContext

    private val connectivityManager =
        appContext.getSystemService(
            Context.CONNECTIVITY_SERVICE
        ) as ConnectivityManager

    fun getNetworkStatus(): NightNetworkStatus {
        return try {
            val network = connectivityManager.activeNetwork
                ?: return NightNetworkStatus(
                    false,
                    false,
                    NightConnectionType.NONE
                )

            val capabilities =
                connectivityManager.getNetworkCapabilities(network)
                    ?: return NightNetworkStatus(
                        false,
                        false,
                        NightConnectionType.NONE
                    )

            val connected = capabilities.hasCapability(
                NetworkCapabilities.NET_CAPABILITY_INTERNET
            )

            val validated = capabilities.hasCapability(
                NetworkCapabilities.NET_CAPABILITY_VALIDATED
            )

            val type = when {
                capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_WIFI
                ) -> NightConnectionType.WIFI

                capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_CELLULAR
                ) -> NightConnectionType.MOBILE

                capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_ETHERNET
                ) -> NightConnectionType.ETHERNET

                else -> NightConnectionType.UNKNOWN
            }

            NightNetworkStatus(
                isConnected = connected,
                hasInternetCapability = validated,
                connectionType = type
            )
        } catch (_: SecurityException) {
            NightNetworkStatus(
                false,
                false,
                NightConnectionType.UNKNOWN
            )
        }
    }

    fun isInternetAvailable(): Boolean {
        return getNetworkStatus().hasInternetCapability
    }

    fun getConnectionType(): NightConnectionType {
        return getNetworkStatus().connectionType
    }

    fun getNetworkDescription(): String {
        val status = getNetworkStatus()

        if (!status.hasInternetCapability) {
            return "Offline mode"
        }

        return when (status.connectionType) {
            NightConnectionType.WIFI -> "Connected through Wi-Fi"
            NightConnectionType.MOBILE -> "Connected through mobile data"
            NightConnectionType.ETHERNET -> "Connected through Ethernet"
            NightConnectionType.NONE -> "No connection"
            NightConnectionType.UNKNOWN -> "Connected through unknown network"
        }
    }
}
