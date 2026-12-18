
package com.nightai.app

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class NightBackupResult(
    val success: Boolean,
    val message: String,
    val backupPath: String? = null
)

class NightBackupManager(context: Context) {

    private val appContext = context.applicationContext

    private val backupDirectory =
        File(appContext.filesDir, "night_storage/backups")

    private val backupSources = listOf(
        File(appContext.filesDir, "night_storage"),
        File(appContext.filesDir, "offline/data")
    )

    init {
        backupDirectory.mkdirs()
    }

    fun createBackup(): NightBackupResult {
        return try {
            val backupFile = File(
                backupDirectory,
                "night_backup_${System.currentTimeMillis()}.zip"
            )

            ZipOutputStream(
                FileOutputStream(backupFile)
            ).use { zipOutput ->

                backupSources.forEach { source ->
                    if (source.exists()) {
                        addDirectoryToZip(
                            source,
                            source.parentFile?.absolutePath.orEmpty(),
                            zipOutput
                        )
                    }
                }
            }

            NightBackupResult(
                success = true,
                message = "Backup created successfully.",
                backupPath = backupFile.absolutePath
            )

        } catch (exception: Exception) {
            NightBackupResult(
                success = false,
                message = exception.message ?: "Backup failed."
            )
        }
    }

    private fun addDirectoryToZip(
        file: File,
        basePath: String,
        zipOutput: ZipOutputStream
    ) {
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                addDirectoryToZip(child, basePath, zipOutput)
            }
            return
        }

        if (!file.isFile) return

        val relativePath = file.absolutePath
            .removePrefix(basePath)
            .trimStart(File.separatorChar)

        zipOutput.putNextEntry(ZipEntry(relativePath))

        FileInputStream(file).use { input ->
            input.copyTo(zipOutput)
        }

        zipOutput.closeEntry()
    }

    fun restoreBackup(backupUri: Uri): NightBackupResult {
        return try {
            val temporaryDirectory = File(
                appContext.cacheDir,
                "night_backup_restore"
            )

            temporaryDirectory.deleteRecursively()
            temporaryDirectory.mkdirs()

            val input = appContext.contentResolver
                .openInputStream(backupUri)
                ?: throw IOException("Cannot open backup file.")

            input.use { stream ->
                ZipInputStream(stream).use { zipInput ->
                    var entry = zipInput.nextEntry

                    while (entry != null) {
                        val outputFile = File(
                            temporaryDirectory,
                            entry.name
                        ).canonicalFile

                        val canonicalRoot =
                            temporaryDirectory.canonicalFile

                        if (
                            outputFile != canonicalRoot &&
                            !outputFile.path.startsWith(
                                canonicalRoot.path + File.separator
                            )
                        ) {
                            throw SecurityException(
                                "Invalid backup archive path."
                            )
                        }

                        if (entry.isDirectory) {
                            outputFile.mkdirs()
                        } else {
                            outputFile.parentFile?.mkdirs()

                            FileOutputStream(outputFile).use { output ->
                                zipInput.copyTo(output)
                            }
                        }

                        zipInput.closeEntry()
                        entry = zipInput.nextEntry
                    }
                }
            }

            val nightStorageBackup = File(
                temporaryDirectory,
                "night_storage"
            )

            val offlineDataBackup = File(
                temporaryDirectory,
                "offline/data"
            )

            if (nightStorageBackup.exists()) {
                copyDirectory(
                    nightStorageBackup,
                    File(appContext.filesDir, "night_storage")
                )
            }

            if (offlineDataBackup.exists()) {
                copyDirectory(
                    offlineDataBackup,
                    File(appContext.filesDir, "offline/data")
                )
            }

            temporaryDirectory.deleteRecursively()

            NightBackupResult(
                success = true,
                message = "Backup restored successfully."
            )

        } catch (exception: Exception) {
            NightBackupResult(
                success = false,
                message = exception.message ?: "Restore failed."
            )
        }
    }

    private fun copyDirectory(
        source: File,
        destination: File
    ) {
        if (source.isDirectory) {
            destination.mkdirs()

            source.listFiles()?.forEach { child ->
                copyDirectory(
                    child,
                    File(destination, child.name)
                )
            }
        } else {
            destination.parentFile?.mkdirs()

            FileInputStream(source).use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    fun listBackups(): List<File> {
        return backupDirectory.listFiles()
            ?.filter {
                it.isFile && it.extension.equals("zip", true)
            }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun deleteBackup(fileName: String): Boolean {
        if (
            fileName.isBlank() ||
            fileName.contains("/") ||
            fileName.contains("\\")
        ) {
            return false
        }

        val file = File(backupDirectory, fileName)

        return file.parentFile?.canonicalFile ==
            backupDirectory.canonicalFile &&
            file.isFile &&
            file.extension.equals("zip", true) &&
            file.delete()
    }
}
