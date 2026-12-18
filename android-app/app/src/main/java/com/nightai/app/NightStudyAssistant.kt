
package com.nightai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class NightStudyNote(
    val id: String,
    val subject: String,
    val title: String,
    val content: String,
    val createdAt: Long
)

data class NightStudyQuestion(
    val subject: String,
    val question: String,
    val difficulty: String = "normal"
)

class NightStudyAssistant(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "night_study_assistant",
        Context.MODE_PRIVATE
    )

    companion object {
        private const val NOTES_KEY = "study_notes"
    }

    fun saveNote(
        subject: String,
        title: String,
        content: String
    ): NightStudyNote {
        val note = NightStudyNote(
            id = java.util.UUID.randomUUID().toString(),
            subject = subject.trim(),
            title = title.trim(),
            content = content.trim(),
            createdAt = System.currentTimeMillis()
        )

        val notes = getNotes().toMutableList()
        notes.add(note)
        saveNotes(notes)

        return note
    }

    fun getNotes(): List<NightStudyNote> {
        val json = prefs.getString(NOTES_KEY, "[]") ?: "[]"
        val result = mutableListOf<NightStudyNote>()

        return try {
            val array = JSONArray(json)

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                result.add(
                    NightStudyNote(
                        id = item.optString("id"),
                        subject = item.optString("subject"),
                        title = item.optString("title"),
                        content = item.optString("content"),
                        createdAt = item.optLong("createdAt")
                    )
                )
            }

            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getNotesBySubject(subject: String): List<NightStudyNote> {
        return getNotes().filter {
            it.subject.equals(subject.trim(), ignoreCase = true)
        }
    }

    fun searchNotes(query: String): List<NightStudyNote> {
        val keyword = query.trim()

        if (keyword.isEmpty()) return emptyList()

        return getNotes().filter {
            it.title.contains(keyword, ignoreCase = true) ||
            it.subject.contains(keyword, ignoreCase = true) ||
            it.content.contains(keyword, ignoreCase = true)
        }
    }

    fun updateNote(
        id: String,
        newTitle: String,
        newContent: String
    ): Boolean {
        val notes = getNotes().toMutableList()
        val index = notes.indexOfFirst { it.id == id }

        if (index == -1) return false

        notes[index] = notes[index].copy(
            title = newTitle.trim(),
            content = newContent.trim()
        )

        saveNotes(notes)
        return true
    }

    fun deleteNote(id: String): Boolean {
        val notes = getNotes().toMutableList()
        val updated = notes.filterNot { it.id == id }

        if (updated.size == notes.size) return false

        saveNotes(updated)
        return true
    }

    fun getSubjects(): List<String> {
        return getNotes()
            .map { it.subject }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sorted()
    }

    fun getNoteCount(): Int = getNotes().size

    fun clearAllNotes() {
        prefs.edit().remove(NOTES_KEY).apply()
    }

    private fun saveNotes(notes: List<NightStudyNote>) {
        val array = JSONArray()

        notes.forEach { note ->
            val item = JSONObject().apply {
                put("id", note.id)
                put("subject", note.subject)
                put("title", note.title)
                put("content", note.content)
                put("createdAt", note.createdAt)
            }

            array.put(item)
        }

        prefs.edit()
            .putString(NOTES_KEY, array.toString())
            .apply()
    }

    fun buildStudyPrompt(
        subject: String,
        question: String,
        language: String = "Hindi"
    ): String {
        return """
            You are NIGHT AI Study Assistant.

            Subject: $subject
            Student Question: $question
            Response Language: $language

            Instructions:
            1. Explain the topic in simple language.
            2. Organize the answer with headings.
            3. Give examples when useful.
            4. Explain difficult words.
            5. Do not invent facts.
            6. If information is uncertain, say so.
        """.trimIndent()
    }

    fun buildQuestionPrompt(
        subject: String,
        topic: String,
        count: Int = 10,
        difficulty: String = "normal"
    ): String {
        return """
            Create $count practice questions.

            Subject: $subject
            Topic: $topic
            Difficulty: $difficulty

            Use clear language.
            Number every question.
            Do not include answers unless requested.
        """.trimIndent()
    }
}
