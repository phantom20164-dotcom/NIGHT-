package com.nightai.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

class NightModelImporter(context: Context) {

    private val appContext = context.applicationContext

    private val storageManager =
        NightOfflineStorageManager(appContext)

    fun importModel(uri: Uri): String {

        val resolver = appContext.contentResolver

        var fileName = "night_model.litertlm"

        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->

            if (cursor.moveToFirst()) {

                val index = cursor.getColumnIndex(
                    OpenableColumns.DISPLAY_NAME
                )

                if (index >= 0) {
                    fileName = cursor.getString(index)
                        ?: fileName
                }
            }
        }

        fileName = fileName.substringAfterLast("/")
            .substringAfterLast("\\")

        require(
            fileName.endsWith(".litertlm", true)
        ) {
            "Only .litertlm model files are supported."
        }

        val directory = File(
            storageManager.getModelDirectory()
        )

        directory.mkdirs()

        val destination = File(directory, fileName)

        require(
            destination.canonicalFile.parentFile ==
                directory.canonicalFile
        ) {
            "Invalid model filename."
        }

        require(!destination.exists()) {
            "Model already exists."
        }

        val temporary = File.createTempFile(
            "night_import_",
            ".tmp",
            directory
        )

        try {

            val input = resolver.openInputStream(uri)
                ?: error("Cannot open model file.")

            input.use { source ->

                temporary.outputStream().use { target ->
                    source.copyTo(target)
                }
            }

            require(temporary.length() > 0L) {
                "Model file is empty."
            }

            check(temporary.renameTo(destination)) {
                "Model import failed."
            }

            return destination.absolutePath

        } finally {

            if (temporary.exists()) {
                temporary.delete()
            }
        }
    }
}
