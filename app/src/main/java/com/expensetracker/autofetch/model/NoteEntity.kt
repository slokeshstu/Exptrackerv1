package com.expensetracker.autofetch.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String = "",
    val content: String = "",
    val isChecklist: Boolean = false,
    val isPinned: Boolean = false,
    val labels: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class NoteChecklistItem(
    val text: String,
    val isChecked: Boolean = false
)

object NoteChecklistHelper {
    private const val UNCHECKED_PREFIX = "[ ] "
    private const val CHECKED_PREFIX = "[x] "

    fun parseItems(content: String): List<NoteChecklistItem> {
        if (content.isBlank()) return emptyList()
        return content.lines()
            .filter { it.isNotBlank() }
            .map { line ->
                when {
                    line.startsWith(CHECKED_PREFIX, ignoreCase = true) ->
                        NoteChecklistItem(line.drop(CHECKED_PREFIX.length), isChecked = true)
                    line.startsWith(UNCHECKED_PREFIX) ->
                        NoteChecklistItem(line.drop(UNCHECKED_PREFIX.length), isChecked = false)
                    else ->
                        NoteChecklistItem(line.trim(), isChecked = false)
                }
            }
    }

    fun serializeItems(items: List<NoteChecklistItem>): String {
        return items
            .filter { it.text.isNotBlank() }
            .joinToString("\n") { item ->
                val prefix = if (item.isChecked) CHECKED_PREFIX else UNCHECKED_PREFIX
                "$prefix${item.text.trim()}"
            }
    }

    fun toggleItemAt(content: String, index: Int): String {
        val items = parseItems(content).toMutableList()
        if (index !in items.indices) return content
        val current = items[index]
        items[index] = current.copy(isChecked = !current.isChecked)
        return serializeItems(items)
    }

    fun toPlainText(content: String): String {
        return parseItems(content).joinToString("\n") { it.text }
    }

    fun fromPlainText(content: String): String {
        val items = content.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { NoteChecklistItem(it, isChecked = false) }
        return serializeItems(items)
    }

    fun parseLabels(labels: String): List<String> {
        return labels.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }
}
