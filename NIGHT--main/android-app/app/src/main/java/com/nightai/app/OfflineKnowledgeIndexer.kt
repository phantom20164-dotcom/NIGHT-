
package com.nightai.app

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Locale

class OfflineKnowledgeIndexer(context: Context) {

    private val appContext = context.applicationContext

    private val knowledgeDirectory =
        File(appContext.filesDir, "knowledge")

    private val databaseFile =
        File(knowledgeDirectory, "knowledge.json")

    private val maxChunkLength = 900

    private val maxChunks = 10000

    data class KnowledgeItem(
        val id: String,
        val source: String,
        val content: String
    )

    init {
        knowledgeDirectory.mkdirs()
    }

    suspend fun indexText(
        sourceName: String,
        content: String
    ): Result<Int> = withContext(Dispatchers.IO) {

        try {
            if (sourceName.isBlank() || content.isBlank()) {
                throw IllegalArgumentException(
                    "Document खाली नहीं हो सकता।"
                )
            }

            val chunks = splitIntoChunks(content)

            if (chunks.isEmpty()) {
                throw IllegalArgumentException(
                    "Document में पढ़ने योग्य जानकारी नहीं मिली।"
                )
            }

            val database = readDatabase()

            val existing = database.filterNot {
                it.source == sourceName
            }.toMutableList()

            val newItems = chunks.mapIndexed { index, text ->

                KnowledgeItem(
                    id = createId(
                        "$sourceName:$index:$text"
                    ),
                    source = sourceName,
                    content = text
                )
            }

            existing.addAll(newItems)

            val finalItems = existing.takeLast(maxChunks)

            saveDatabase(finalItems)

            Result.success(newItems.size)

        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun importDocument(
        uri: Uri,
        sourceName: String
    ): Result<Int> = withContext(Dispatchers.IO) {

        try {
            val name = sourceName.lowercase(Locale.ROOT)

            if (!name.endsWith(".txt") &&
                !name.endsWith(".md")
            ) {
                throw IllegalArgumentException(
                    "अभी केवल TXT और Markdown फाइल समर्थित हैं।"
                )
            }

            val content = appContext.contentResolver
                .openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: throw IllegalStateException(
                    "Document पढ़ा नहीं जा सका।"
                )

            indexText(sourceName, content)

        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun search(
        query: String,
        limit: Int = 5
    ): List<KnowledgeItem> =
        withContext(Dispatchers.IO) {

            if (query.isBlank()) return@withContext emptyList()

            val words = tokenize(query)

            if (words.isEmpty()) {
                return@withContext emptyList()
            }

            readDatabase()
                .mapNotNull { item ->

                    val text = tokenize(item.content)
                    val score = words.count {
                        it in text
                    }

                    if (score > 0) {
                        item to score
                    } else {
                        null
                    }
                }
                .sortedByDescending { it.second }
                .take(limit.coerceIn(1, 20))
                .map { it.first }
        }

    suspend fun getDocumentCount(): Int =
        withContext(Dispatchers.IO) {

            readDatabase()
                .map { it.source }
                .distinct()
                .size
        }

    suspend fun getChunkCount(): Int =
        withContext(Dispatchers.IO) {
            readDatabase().size
        }

    suspend fun removeDocument(
        sourceName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {

        try {
            val remaining = readDatabase().filterNot {
                it.source == sourceName
            }

            saveDatabase(remaining)

            Result.success(Unit)

        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun clearKnowledge(): Result<Unit> =
        withContext(Dispatchers.IO) {

            try {
                if (databaseFile.exists() &&
                    !databaseFile.delete()
                ) {
                    throw IllegalStateException(
                        "Knowledge Database हटाया नहीं जा सका।"
                    )
                }

                Result.success(Unit)

            } catch (error: Exception) {
                Result.failure(error)
            }
        }

    private fun splitIntoChunks(
        text: String
    ): List<String> {

        val cleaned = text
            .replace("\r\n", "\n")
            .replace(Regex("[ \\t]+"), " ")
            .trim()

        if (cleaned.isEmpty()) return emptyList()

        val result = mutableListOf<String>()

        var position = 0

        while (position < cleaned.length) {

            val end = minOf(
                position + maxChunkLength,
                cleaned.length
            )

            var splitAt = end

            if (end < cleaned.length) {

                val paragraphBreak =
                    cleaned.lastIndexOf("\n", end)

                val sentenceBreak =
                    cleaned.lastIndexOf(". ", end)

                val bestBreak = maxOf(
                    paragraphBreak,
                    sentenceBreak
                )

                if (bestBreak > position + 300) {
                    splitAt = bestBreak + 1
                }
            }

            val chunk = cleaned
                .substring(position, splitAt)
                .trim()

            if (chunk.isNotEmpty()) {
                result.add(chunk)
            }

            position = splitAt.coerceAtLeast(position + 1)
        }

        return result
    }

    private fun tokenize(value: String): Set<String> {
        return value.lowercase(Locale.ROOT)
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length > 1 }
            .toSet()
    }

    private fun createId(value: String): String {

        val bytes = MessageDigest
            .getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))

        return bytes.joinToString("") {
            "%02x".format(it)
        }
    }

    private fun readDatabase(): List<KnowledgeItem> {

        if (!databaseFile.exists()) {
            return emptyList()
        }

        return try {

            val array = JSONArray(
                databaseFile.readText(Charsets.UTF_8)
            )

            (0 until array.length()).mapNotNull { index ->

                val item = array.optJSONObject(index)
                    ?: return@mapNotNull null

                val id = item.optString("id")
                val source = item.optString("source")
                val content = item.optString("content")

                if (id.isBlank() ||
                    source.isBlank() ||
                    content.isBlank()
                ) {
                    null
                } else {
                    KnowledgeItem(id, source, content)
                }
            }

        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveDatabase(
        items: List<KnowledgeItem>
    ) {

        val array = JSONArray()

        items.takeLast(maxChunks).forEach { item ->

            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("source", item.source)
                    .put("content", item.content)
            )
        }

        val temporary = File(
            knowledgeDirectory,
            "knowledge.tmp"
        )

        temporary.writeText(
            array.toString(),
            Charsets.UTF_8
        )

        if (databaseFile.exists() &&
            !databaseFile.delete()
        ) {
            temporary.delete()

            throw IllegalStateException(
                "पुराना Database सुरक्षित नहीं हटाया जा सका।"
            )
        }

        if (!temporary.renameTo(databaseFile)) {
            throw IllegalStateException(
                "Knowledge Database सेव नहीं हो सका।"
            )
        }
    }
}
