
package com.nightai.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

enum class NightSyncStatus {
    SUCCESS,
    NO_INTERNET,
    NO_DATA,
    FAILED
}

data class NightSyncResult(
    val status: NightSyncStatus,
    val uploadedFiles: Int = 0,
    val downloadedFiles: Int = 0,
    val message: String
)

interface NightRemoteStorage {
    suspend fun upload(
        fileName: String,
        content: ByteArray,
        checksum: String
    ): Boolean

    suspend fun downloadAll(): List<NightRemoteFile>
}

data class NightRemoteFile(
    val fileName: String,
    val content: ByteArray,
    val checksum: String
)

class NightDataSyncManager(
    context: Context,
    private val networkManager: NightNetworkManager,
    private val remoteStorage: NightRemoteStorage?
) {

    private val appContext = context.applicationContext

    private val syncDirectory =
        File(appContext.filesDir, "night_storage/sync")

    init {
        syncDirectory.mkdirs()
    }

    suspend fun sync(): NightSyncResult =
        withContext(Dispatchers.IO) {

            if (!networkManager.isInternetAvailable()) {
                return@withContext NightSyncResult(
                    status = NightSyncStatus.NO_INTERNET,
                    message = "Internet is unavailable. Local data is preserved."
                )
            }

            val storage = remoteStorage
                ?: return@withContext NightSyncResult(
                    status = NightSyncStatus.FAILED,
                    message = "Remote storage provider is not connected."
                )

            try {
                val localFiles = syncDirectory
                    .listFiles()
                    ?.filter { it.isFile }
                    ?: emptyList()

                if (localFiles.isEmpty()) {
                    return@withContext NightSyncResult(
                        status = NightSyncStatus.NO_DATA,
                        message = "No local sync files found."
                    )
                }

                var uploaded = 0

                for (file in localFiles) {
                    val content = file.readBytes()
                    val checksum = sha256(content)

                    val success = storage.upload(
                        fileName = file.name,
                        content = content,
                        checksum = checksum
                    )

                    if (success) uploaded++
                }

                val remoteFiles = storage.downloadAll()
                var downloaded = 0

                for (remoteFile in remoteFiles) {
                    if (!isSafeFileName(remoteFile.fileName)) {
                        continue
                    }

                    if (sha256(remoteFile.content) != remoteFile.checksum) {
                        continue
                    }

                    val localFile = File(
                        syncDirectory,
                        remoteFile.fileName
                    )

                    if (!localFile.exists()) {
                        localFile.writeBytes(remoteFile.content)
                        downloaded++
                    }
                }

                NightSyncResult(
                    status = NightSyncStatus.SUCCESS,
                    uploadedFiles = uploaded,
                    downloadedFiles = downloaded,
                    message = "Synchronization completed."
                )

            } catch (exception: Exception) {
                NightSyncResult(
                    status = NightSyncStatus.FAILED,
                    message = exception.message
                        ?: "Synchronization failed."
                )
            }
        }

    private fun isSafeFileName(name: String): Boolean {
        return name.isNotBlank() &&
            name != "." &&
            name != ".." &&
            !name.contains("/") &&
            !name.contains("\\")
    }

    private fun sha256(content: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(content)

        return digest.joinToString("") {
            "%02x".format(it)
        }
    }
}
