package com.nightai.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore

object NightDataFolder {

    private const val FOLDER_NAME = "NIGHT AI"
    private const val MARKER_NAME = "NIGHT_AI_DATA_FOLDER_CREATED.txt"

    fun createFolder(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return false
        }

        val resolver = context.contentResolver
        val collection =
            MediaStore.Files.getContentUri("external")

        val relativePath =
            Environment.DIRECTORY_DOCUMENTS +
                "/$FOLDER_NAME/"

        val selection =
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND " +
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ?"

        val selectionArgs = arrayOf(
            MARKER_NAME,
            relativePath
        )

        try {
            resolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID),
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    return true
                }
            }

            val values = ContentValues().apply {
                put(
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MARKER_NAME
                )
                put(
                    MediaStore.MediaColumns.MIME_TYPE,
                    "text/plain"
                )
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    relativePath
                )
                put(
                    MediaStore.MediaColumns.IS_PENDING,
                    1
                )
            }

            val uri: Uri =
                resolver.insert(collection, values)
                    ?: return false

            try {
                resolver.openOutputStream(uri)?.use { output ->
                    output.write(
                        "NIGHT AI data folder is ready."
                            .toByteArray(Charsets.UTF_8)
                    )
                } ?: throw Exception("Cannot open folder file")

                val completed = ContentValues().apply {
                    put(
                        MediaStore.MediaColumns.IS_PENDING,
                        0
                    )
                }

                resolver.update(uri, completed, null, null)
                return true

            } catch (error: Exception) {
                resolver.delete(uri, null, null)
                return false
            }

        } catch (error: Exception) {
            return false
        }
    }
}

