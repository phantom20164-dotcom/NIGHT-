package com.nightai.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

enum class NightActionStatus {
    SUCCESS,
    FAILED,
    NOT_ALLOWED,
    NOT_FOUND
}

data class NightActionResult(
    val status: NightActionStatus,
    val message: String
)

class NightAppActionManager(context: Context) {

    private val appContext = context.applicationContext

    private val phoneScanner =
        NightPhoneScanner(appContext)

    fun openApp(packageName: String): NightActionResult {
        if (packageName.isBlank()) {
            return NightActionResult(
                NightActionStatus.NOT_FOUND,
                "App package name is empty."
            )
        }

        val launched = phoneScanner.launchApp(packageName)

        return if (launched) {
            NightActionResult(
                NightActionStatus.SUCCESS,
                "App launch requested successfully."
            )
        } else {
            NightActionResult(
                NightActionStatus.NOT_FOUND,
                "App not found or could not be opened."
            )
        }
    }

    fun openAppSettings(): NightActionResult {
        return executeIntent(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${appContext.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            "App settings opened."
        )
    }

    fun openDeviceSettings(): NightActionResult {
        return executeIntent(
            Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            "Device settings opened."
        )
    }

    fun openStorageSettings(): NightActionResult {
        return executeIntent(
            Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            "Storage settings opened."
        )
    }

    private fun executeIntent(
        intent: Intent,
        successMessage: String
    ): NightActionResult {
        return try {
            if (intent.resolveActivity(appContext.packageManager) == null) {
                return NightActionResult(
                    NightActionStatus.NOT_FOUND,
                    "Requested screen is unavailable."
                )
            }

            appContext.startActivity(intent)

            NightActionResult(
                NightActionStatus.SUCCESS,
                successMessage
            )
        } catch (exception: SecurityException) {
            NightActionResult(
                NightActionStatus.NOT_ALLOWED,
                exception.message ?: "Permission denied."
            )
        } catch (exception: Exception) {
            NightActionResult(
                NightActionStatus.FAILED,
                exception.message ?: "Action failed."
            )
        }
    }
}
