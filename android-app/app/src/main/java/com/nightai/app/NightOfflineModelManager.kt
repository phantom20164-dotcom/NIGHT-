package com.nightai.app

import android.content.Context
import java.io.File

enum class NightModelStatus {
    NOT_INSTALLED,
    AVAILABLE,
    INVALID,
    MISSING
}

data class NightModelInfo(
    val name: String,
    val filePath: String,
    val sizeBytes: Long,
    val status: NightModelStatus
)

class NightOfflineModelManager(
    context: Context
) {

    private val appContext =
        context.applicationContext

    private val storageManager =
        NightOfflineStorageManager(appContext)

    private val modelDirectory: File =
        File(storageManager.getModelDirectory())

    init {
        if (!modelDirectory.exists()) {
            modelDirectory.mkdirs()
        }
    }

    fun getModelDirectory(): File {
        return modelDirectory
    }

    fun listModels(): List<NightModelInfo> {

        val files = modelDirectory.listFiles()
            ?: return emptyList()

        return files
            .filter { it.isFile }
            .map { file ->

                NightModelInfo(
                    name = file.name,
                    filePath = file.absolutePath,
                    sizeBytes = file.length(),
                    status = validateModelFile(file)
                )
            }
            .sortedBy { it.name }
    }

    fun getModelInfo(
        fileName: String
    ): NightModelInfo? {

        val safeName = safeFileName(fileName)
            ?: return null

        val file = File(modelDirectory, safeName)

        if (!file.exists() || !file.isFile) {

            return NightModelInfo(
                name = safeName,
                filePath = file.absolutePath,
                sizeBytes = 0L,
                status = NightModelStatus.MISSING
            )
        }

        return NightModelInfo(
            name = file.name,
            filePath = file.absolutePath,
            sizeBytes = file.length(),
            status = validateModelFile(file)
        )
    }

    fun validateModelFile(
        file: File
    ): NightModelStatus {

        if (!file.exists()) {
            return NightModelStatus.MISSING
        }

        if (!file.isFile) {
            return NightModelStatus.INVALID
        }

        if (!file.canRead() || file.length() <= 0L) {
            return NightModelStatus.INVALID
        }

        if (!file.extension.equals(
                "litertlm",
                ignoreCase = true
            )
        ) {
            return NightModelStatus.INVALID
        }

        return NightModelStatus.AVAILABLE
    }

    fun hasAvailableModel(): Boolean {

        return listModels().any {
            it.status == NightModelStatus.AVAILABLE
        }
    }

    fun getTotalModelStorage(): Long {

        return listModels()
            .filter {
                it.status == NightModelStatus.AVAILABLE
            }
            .sumOf {
                it.sizeBytes
            }
    }

    fun deleteModel(
        fileName: String
    ): Boolean {

        val safeName = safeFileName(fileName)
            ?: return false

        val file = File(modelDirectory, safeName)

        return file.exists() &&
            file.isFile &&
            file.delete()
    }

    fun getModelStatus(): NightModelStatus {

        if (!modelDirectory.exists()) {
            return NightModelStatus.NOT_INSTALLED
        }

        return if (hasAvailableModel()) {
            NightModelStatus.AVAILABLE
        } else {
            NightModelStatus.NOT_INSTALLED
        }
    }

    private fun safeFileName(
        name: String
    ): String? {

        val cleaned = name.trim()

        if (cleaned.isBlank()) return null
        if (cleaned.contains("/")) return null
        if (cleaned.contains("\\")) return null
        if (cleaned.contains(":")) return null
        if (cleaned == ".") return null
        if (cleaned == "..") return null

        return cleaned
    }
}
