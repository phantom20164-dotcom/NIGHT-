
package com.nightai.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class OfflineModelLoader(context: Context) {

    private val appContext = context.applicationContext

    private val modelDirectory =
        File(appContext.filesDir, "models")

    private val modelFile =
        File(modelDirectory, "night-model.litertlm")

    private val temporaryFile =
        File(modelDirectory, "night-model.tmp")

    data class ImportResult(
        val file: File,
        val sizeBytes: Long,
        val message: String
    )

    fun getModelFile(): File {
        return modelFile
    }

    fun isModelAvailable(): Boolean {
        return modelFile.exists() &&
            modelFile.isFile &&
            modelFile.length() > 0
    }

    fun getModelSize(): Long {
        return if (isModelAvailable()) {
            modelFile.length()
        } else {
            0L
        }
    }

    suspend fun importModel(uri: Uri): Result<ImportResult> =
        withContext(Dispatchers.IO) {

            try {
                modelDirectory.mkdirs()

                val displayName = getDisplayName(uri)

                if (!displayName.endsWith(
                        ".litertlm",
                        ignoreCase = true
                    )
                ) {
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            "कृपया .litertlm AI Model फाइल चुनें।"
                        )
                    )
                }

                val expectedSize = getSourceSize(uri)

                if (expectedSize == 0L) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "चुनी गई मॉडल फाइल खाली है।"
                        )
                    )
                }

                val availableSpace =
                    StatFs(modelDirectory.absolutePath)
                        .availableBytes

                if (expectedSize > 0 &&
                    availableSpace < expectedSize
                ) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "फोन में मॉडल Import करने के लिए पर्याप्त खाली जगह नहीं है।"
                        )
                    )
                }

                val input =
                    appContext.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException(
                            "मॉडल फाइल पढ़ी नहीं जा सकी।"
                        )

                var copiedBytes = 0L

                input.use { source ->
                    FileOutputStream(temporaryFile).use { output ->

                        val buffer = ByteArray(64 * 1024)

                        while (true) {
                            val count = source.read(buffer)

                            if (count < 0) break

                            output.write(buffer, 0, count)
                            copiedBytes += count
                        }

                        output.flush()
                        output.fd.sync()
                    }
                }

                if (copiedBytes == 0L) {
                    temporaryFile.delete()

                    throw IllegalStateException(
                        "मॉडल Import नहीं हुआ।"
                    )
                }

                if (expectedSize > 0 &&
                    copiedBytes != expectedSize
                ) {
                    temporaryFile.delete()

                    throw IllegalStateException(
                        "मॉडल की Copy अधूरी है।"
                    )
                }

                if (modelFile.exists() &&
                    !modelFile.delete()
                ) {
                    throw IllegalStateException(
                        "पुरानी मॉडल फाइल को बदल नहीं सके।"
                    )
                }

                if (!temporaryFile.renameTo(modelFile)) {
                    throw IllegalStateException(
                        "नई मॉडल फाइल सुरक्षित नहीं हो सकी।"
                    )
                }

                Result.success(
                    ImportResult(
                        file = modelFile,
                        sizeBytes = copiedBytes,
                        message = "AI Model सफलतापूर्वक Import हो गया।"
                    )
                )

            } catch (error: Exception) {

                temporaryFile.delete()

                Result.failure(error)
            }
        }

    private fun getDisplayName(uri: Uri): String {

        var name: String? = null

        appContext.contentResolver.query(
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
                    name = cursor.getString(index)
                }
            }
        }

        return name ?: uri.lastPathSegment.orEmpty()
    }

    private fun getSourceSize(uri: Uri): Long {

        return try {
            appContext.contentResolver
                .openAssetFileDescriptor(uri, "r")
                ?.use { it.length }
                ?: -1L
        } catch (_: Exception) {
            -1L
        }
    }

    suspend fun deleteModel(): Result<Unit> =
        withContext(Dispatchers.IO) {

            try {
                if (modelFile.exists() && !modelFile.delete()) {
                    throw IllegalStateException(
                        "मॉडल फाइल हटाई नहीं जा सकी।"
                    )
                }

                temporaryFile.delete()

                Result.success(Unit)

            } catch (error: Exception) {
                Result.failure(error)
            }
        }
}
