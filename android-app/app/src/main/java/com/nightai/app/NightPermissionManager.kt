
package com.nightai.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

data class NightPermissionInfo(
    val permission: String,
    val granted: Boolean,
    val description: String
)

class NightPermissionManager(context: Context) {

    private val appContext = context.applicationContext

    fun checkPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            permission
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getPermissionStatus(): List<NightPermissionInfo> {
        val permissions = mutableListOf(
            NightPermissionInfo(
                Manifest.permission.RECORD_AUDIO,
                checkPermission(Manifest.permission.RECORD_AUDIO),
                "Microphone access for voice chat"
            ),
            NightPermissionInfo(
                Manifest.permission.CAMERA,
                checkPermission(Manifest.permission.CAMERA),
                "Camera access for camera features"
            ),
            NightPermissionInfo(
                Manifest.permission.ACCESS_FINE_LOCATION,
                checkPermission(Manifest.permission.ACCESS_FINE_LOCATION),
                "Precise location access"
            ),
            NightPermissionInfo(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                checkPermission(Manifest.permission.ACCESS_COARSE_LOCATION),
                "Approximate location access"
            )
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(
                NightPermissionInfo(
                    Manifest.permission.POST_NOTIFICATIONS,
                    checkPermission(Manifest.permission.POST_NOTIFICATIONS),
                    "Notification access"
                )
            )
        }

        return permissions
    }

    fun getMissingPermissions(): List<NightPermissionInfo> {
        return getPermissionStatus().filter { !it.granted }
    }

    fun isPermissionGranted(permission: String): Boolean {
        return checkPermission(permission)
    }

    fun getPermissionSummary(): String {
        val permissions = getPermissionStatus()

        val granted = permissions.count { it.granted }
        val missing = permissions.size - granted

        return """
            NIGHT AI PERMISSIONS

            Total: ${permissions.size}
            Granted: $granted
            Missing: $missing
        """.trimIndent()
    }
}
