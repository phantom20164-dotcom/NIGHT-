package com.nightai.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

class ConnectionMonitor(context: Context) {

    private val connectivityManager =
        context.getSystemService(
            Context.CONNECTIVITY_SERVICE
        ) as ConnectivityManager

    fun isOnline(): Boolean {
        val network =
            connectivityManager.activeNetwork ?: return false

        val capabilities =
            connectivityManager.getNetworkCapabilities(network)
                ?: return false

        return capabilities.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_INTERNET
        ) && capabilities.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_VALIDATED
        )
    }

    fun currentMode(): String {
        return if (isOnline()) {
            "ONLINE"
        } else {
            "OFFLINE"
        }
    }
}
