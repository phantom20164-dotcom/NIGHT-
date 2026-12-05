
package com.nightai.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.IOException

object NightMemoryBackup {

    private const val FOLDER_NAME = "NIGHT AI"
    private const val FILE_PREFIX = "NIGHT_AI_Memory_Backup_"

    // यादों का बैकअप Documents/NIGHT AI में सेव करें
    fun createBackup(context: Context): Uri? {

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return null
        }

        return try {
            val memoryStore = LocalMemoryStore(context)
            val backupJson = memoryStore.exportJson()

            val fileName = FILE_PREFIX +
                System.currentTimeMillis() + ".json"

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOCUMENTS + "/" +
                        FOLDER_NAME + "/"
                )
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val resolver = context.contentResolver

            val uri = resolver.insert(
                MediaStore.Files.getContentUri("external"),
                values
            ) ?: return null

            try {
                resolver.openOutputStream(uri)?.use { output ->
                    output.write(backupJson.toByteArray(Charsets.UTF_8))
                } ?: throw IOException("Backup file could not be opened")

                val completed = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }

                resolver.update(uri, completed, null, null)

                uri

            } catch (error: Exception) {
                resolver.delete(uri, null, null)
                throw error
            }

        } catch (_: Exception) {
            null
        }
    }

    // चुनी हुई JSON backup file से यादें वापस लाएँ
    fun restoreBackup(
        context: Context,
        fileUri: Uri
    ): Boolean {

        return try {
            val jsonText = context.contentResolver
                .openInputStream(fileUri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: return false

            LocalMemoryStore(context).importJson(jsonText)

        } catch (_: Exception) {
            false
        }
    }
}
