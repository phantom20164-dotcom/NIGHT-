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

class NightOfflineModelManager(context: Context) {

    private val storageManager =
        NightOfflineStorageManager(context.applicationContext)

    private val modelDirectory =
        File(storageManager.getModelDirectory())

    init {
        modelDirectory.mkdirs()
    }

    fun getModelDirectory(): File {
        return modelDirectory
    }

    fun listModels(): List<NightModelInfo> {
        return modelDirectory.listFiles()
            ?.filter { it.isFile }
            ?.map { file ->
                NightModelInfo(
                    name = file.name,
                    filePath = file.absolutePath,
                    sizeBytes = file.length(),
                    status = validateModelFile(file)
                )
            } ?: emptyList()
    }

    fun getModelInfo(fileName: String): NightModelInfo? {
        val safeName = safeFileName(fileName)
            ?: return null

        val file = File(modelDirectory, safeName)

        return NightModelInfo(
            name = safeName,
            filePath = file.absolutePath,
            sizeBytes = if (file.isFile) file.length() else 0L,
            status = validateModelFile(file)
        )
    }

    fun validateModelFile(file: File): NightModelStatus {

        if (!file.exists()) {
            return NightModelStatus.MISSING
        }

        if (!file.isFile || file.length() <= 0L) {
            return NightModelStatus.INVALID
        }

        return if (
            file.extension.equals("litertlm", true)
        ) {
            NightModelStatus.AVAILABLE
        } else {
            NightModelStatus.INVALID
        }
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
            .sumOf { it.sizeBytes }
    }

    fun deleteModel(fileName: String): Boolean {

        val safeName = safeFileName(fileName)
            ?: return false

        val file = File(modelDirectory, safeName)

        return file.isFile && file.delete()
    }

    fun getModelStatus(): NightModelStatus {

        return if (hasAvailableModel()) {
            NightModelStatus.AVAILABLE
        } else {
            NightModelStatus.NOT_INSTALLED
        }
    }

    private fun safeFileName(name: String): String? {

        val cleaned = name.trim()

        if (cleaned.isBlank()) return null
        if (cleaned == "." || cleaned == "..") return null
        if (cleaned.contains("/")) return null
        if (cleaned.contains("\\")) return null
        if (cleaned.contains(":")) return null

        return cleaned
    }
}
