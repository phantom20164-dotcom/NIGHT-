
package com.nightai.app

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException

data class NightFileInfo(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
    val lastModified: Long
)

class NightFileManager(context: Context) {

    private val appContext = context.applicationContext

    private val storageDirectory: File =
        File(appContext.filesDir, "night_storage")

    init {
        if (!storageDirectory.exists()) {
            storageDirectory.mkdirs()
        }
    }

    fun getStorageDirectory(): String {
        return storageDirectory.absolutePath
    }

    fun listFiles(): List<NightFileInfo> {
        val files = storageDirectory.listFiles()
            ?: return emptyList()

        return files.map { file ->
            NightFileInfo(
                name = file.name,
                path = file.absolutePath,
                sizeBytes = if (file.isFile) file.length() else 0L,
                isDirectory = file.isDirectory,
                lastModified = file.lastModified()
            )
        }
    }

    fun createDirectory(name: String): Boolean {
        if (!isSafeName(name)) return false

        val directory = File(storageDirectory, name)
        return directory.mkdirs()
    }

    fun saveTextFile(
        name: String,
        content: String
    ): Boolean {
        if (!isSafeName(name)) return false

        return try {
            val file = File(storageDirectory, name)
            file.writeText(content, Charsets.UTF_8)
            true
        } catch (_: IOException) {
            false
        }
    }

    fun readTextFile(name: String): String? {
        if (!isSafeName(name)) return null

        return try {
            val file = File(storageDirectory, name)

            if (!file.isFile) return null
            if (file.length() > 2 * 1024 * 1024) return null

            file.readText(Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun importTextFile(
        sourceUri: Uri,
        destinationName: String
    ): Boolean {
        if (!isSafeName(destinationName)) return false

        return try {
            val destination = File(storageDirectory, destinationName)

            appContext.contentResolver.openInputStream(sourceUri)
                ?.use { input ->
                    destination.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 8192)
                    }
                } ?: return false

            true
        } catch (_: Exception) {
            false
        }
    }

    fun deleteFile(name: String): Boolean {
        if (!isSafeName(name)) return false

        val file = File(storageDirectory, name)

        if (!file.exists() || file.isDirectory) return false

        return file.delete()
    }

    fun getStorageUsedBytes(): Long {
        return storageDirectory.walkTopDown()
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
