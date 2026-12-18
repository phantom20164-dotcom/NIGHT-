package com.nightai.app

import android.content.Context
import java.io.File

data class NightStorageInfo(
    val folderName: String,
    val folderPath: String,
    val totalFiles: Int,
    val totalSizeBytes: Long,
    val availableStorageBytes: Long
)

data class NightModelFile(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val exists: Boolean
)

class NightOfflineStorageManager(context: Context) {

    private val appContext = context.applicationContext

    private val offlineDirectory =
        File(appContext.filesDir, "night_offline")

    private val modelDirectory =
        File(offlineDirectory, "models")

    private val dataDirectory =
        File(offlineDirectory, "data")

    init {
        offlineDirectory.mkdirs()
        modelDirectory.mkdirs()
        dataDirectory.mkdirs()
    }

    fun getOfflineDirectory(): String =
        offlineDirectory.absolutePath

    fun getModelDirectory(): String =
        modelDirectory.absolutePath

    fun getDataDirectory(): String =
        dataDirectory.absolutePath

    fun getStorageInfo(): NightStorageInfo {

        val files = offlineDirectory.walkTopDown()
            .filter { it.isFile }
            .toList()

        val totalSize = files.sumOf { it.length() }

        val availableStorage =
            offlineDirectory.usableSpace

        return NightStorageInfo(
            folderName = offlineDirectory.name,
            folderPath = offlineDirectory.absolutePath,
            totalFiles = files.size,
            totalSizeBytes = totalSize,
            availableStorageBytes = availableStorage
        )
    }

    fun getModelFiles(): List<NightModelFile> {

        return modelDirectory.listFiles()
            ?.filter { it.isFile }
            ?.map { file ->
                NightModelFile(
                    name = file.name,
                    path = file.absolutePath,
                    sizeBytes = file.length(),
                    exists = file.exists()
                )
            } ?: emptyList()
    }

    fun getModelFile(name: String): File? {

        if (!isSafeName(name)) return null

        val file = File(modelDirectory, name)

        return if (file.isFile && file.canonicalFile.parentFile ==
            modelDirectory.canonicalFile
        ) file else null
    }

    fun getDataFile(name: String): File? {

        if (!isSafeName(name)) return null

        val file = File(dataDirectory, name)

        return if (file.isFile && file.canonicalFile.parentFile ==
            dataDirectory.canonicalFile
        ) file else null
    }

    fun deleteModelFile(name: String): Boolean {

        val file = getModelFile(name) ?: return false

        return file.delete()
    }

    fun deleteDataFile(name: String): Boolean {

        val file = getDataFile(name) ?: return false

        return file.delete()
    }

    fun getModelStorageUsedBytes(): Long {
        return modelDirectory.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    fun getDataStorageUsedBytes(): Long {
        return dataDirectory.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    private fun isSafeName(name: String): Boolean {
        return name.isNotBlank() &&
            name != "." &&
            name != ".." &&
            !name.contains("/") &&
            !name.contains("\\") &&
            !name.contains(":")
    }
}

