
package com.nightai.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class NightOfflineModelDownloader(context: Context) {

    private val modelDirectory =
        File(context.applicationContext.filesDir, "offline/models")

    init {
        modelDirectory.mkdirs()
    }

    suspend fun download(
        modelUrl: String,
        fileName: String,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): File = withContext(Dispatchers.IO) {

        require(modelUrl.startsWith("https://")) {
            "Secure HTTPS model URL required."
        }

        require(
            fileName.isNotBlank() &&
            fileName.endsWith(".litertlm", ignoreCase = true) &&
            !fileName.contains("/") &&
            !fileName.contains("\\") &&
            fileName != "." &&
            fileName != ".."
        ) {
            "Invalid model filename."
        }

        val destination = File(modelDirectory, fileName)
        val temporary = File(modelDirectory, "$fileName.part")

        var connection: HttpURLConnection? = null

        try {
            connection = (URL(modelUrl)
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20000
                readTimeout = 60000
                instanceFollowRedirects = true
            }

            connection.connect()

            if (connection.url.protocol != "https") {
                throw IOException("Insecure download redirect.")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException(
                    "Download failed: HTTP ${connection.responseCode}"
                )
            }

            val total = connection.contentLengthLong
            var downloaded = 0L

            connection.inputStream.buffered().use { input ->
                temporary.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)

                    while (true) {
                        currentCoroutineContext().ensureActive()

                        val count = input.read(buffer)
                        if (count < 0) break

                        output.write(buffer, 0, count)
                        downloaded += count
                        onProgress(downloaded, total)
                    }
                }
            }

            if (downloaded <= 0L) {
                throw IOException("Downloaded model is empty.")
            }

            if (total > 0L && downloaded != total) {
                throw IOException("Model download is incomplete.")
            }

            if (destination.exists() && !destination.delete()) {
                throw IOException("Cannot replace existing model.")
            }

            if (!temporary.renameTo(destination)) {
                throw IOException("Cannot save downloaded model.")
            }

            destination

        } catch (error: Exception) {
            temporary.delete()
            throw error
        } finally {
            connection?.disconnect()
        }
    }
}
