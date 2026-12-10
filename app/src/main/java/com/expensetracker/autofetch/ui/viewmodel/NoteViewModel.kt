package com.expensetracker.autofetch.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.expensetracker.autofetch.data.repository.NoteRepository
import com.expensetracker.autofetch.model.NoteChecklistHelper
import com.expensetracker.autofetch.model.NoteEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class NoteQuickFilter(val label: String) {
    ALL("All"),
    PINNED("Pinned"),
    CHECKLISTS("Checklists")
}

data class NoteUiState(
    val notes: List<NoteEntity> = emptyList(),
    val allNotes: List<NoteEntity> = emptyList(),
    val pinnedNotes: List<NoteEntity> = emptyList(),
    val otherNotes: List<NoteEntity> = emptyList(),
    val searchQuery: String = "",
    val quickFilter: NoteQuickFilter = NoteQuickFilter.ALL,
    val selectedLabel: String? = null,
    val availableLabels: List<String> = emptyList(),
    val isGridView: Boolean = true,
    val pinnedCount: Int = 0,
    val checklistCount: Int = 0
)

class NoteViewModel(
    private val repository: NoteRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val quickFilter = MutableStateFlow(NoteQuickFilter.ALL)
    private val selectedLabel = MutableStateFlow<String?>(null)
    private val isGridView = MutableStateFlow(true)

    val uiState: StateFlow<NoteUiState> = combine(
        repository.allNotes,
        searchQuery,
        quickFilter,
        selectedLabel,
        isGridView
    ) { allNotes, query, filter, labelFilter, gridView ->
        val labels = allNotes
            .flatMap { NoteChecklistHelper.parseLabels(it.labels) }
            .distinctBy { it.lowercase() }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)

        val filtered = allNotes.filter { note ->
            val matchesQuick = when (filter) {
                NoteQuickFilter.ALL -> true
                NoteQuickFilter.PINNED -> note.isPinned
                NoteQuickFilter.CHECKLISTS -> note.isChecklist
            }
            val matchesLabel = labelFilter == null || NoteChecklistHelper.parseLabels(note.labels)
                .any { it.equals(labelFilter, ignoreCase = true) }
            val trimmedQuery = query.trim()
            val matchesQuery = trimmedQuery.isBlank() ||
                note.title.contains(trimmedQuery, ignoreCase = true) ||
                note.content.contains(trimmedQuery, ignoreCase = true) ||
                note.labels.contains(trimmedQuery, ignoreCase = true)

            matchesQuick && matchesLabel && matchesQuery
        }

        NoteUiState(
            notes = filtered,
            allNotes = allNotes,
            pinnedNotes = filtered.filter { it.isPinned },
            otherNotes = filtered.filter { !it.isPinned },
            searchQuery = query,
            quickFilter = filter,
            selectedLabel = labelFilter,
            availableLabels = labels,
            isGridView = gridView,
            pinnedCount = allNotes.count { it.isPinned },
            checklistCount = allNotes.count { it.isChecklist }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NoteUiState()
    )

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setQuickFilter(filter: NoteQuickFilter) {
        quickFilter.value = filter
    }

    fun setSelectedLabel(label: String?) {
        selectedLabel.value = if (selectedLabel.value.equals(label, ignoreCase = true)) null else label
    }

    fun toggleViewMode() {
        isGridView.value = !isGridView.value
    }

    fun addNote(
        title: String,
        content: String,
        isChecklist: Boolean,
        isPinned: Boolean,
        labels: String
    ) {
        if (title.isBlank() && content.isBlank()) return
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            repository.insertNote(
                NoteEntity(
                    title = title.trim(),
                    content = content.trimEnd(),
                    isChecklist = isChecklist,
                    isPinned = isPinned,
                    labels = labels.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    fun updateNote(note: NoteEntity) {
        if (note.title.isBlank() && note.content.isBlank()) {
            deleteNote(note.id)
            return
        }
        viewModelScope.launch {
            repository.updateNote(
                note.copy(
                    title = note.title.trim(),
                    content = note.content.trimEnd(),
                    labels = note.labels.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun togglePin(note: NoteEntity) {
        viewModelScope.launch {
            repository.updateNote(
                note.copy(
                    isPinned = !note.isPinned,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun toggleChecklistItem(note: NoteEntity, itemIndex: Int) {
        if (!note.isChecklist) return
        val updatedContent = NoteChecklistHelper.toggleItemAt(note.content, itemIndex)
        viewModelScope.launch {
            repository.updateNote(
                note.copy(
                    content = updatedContent,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repository.deleteNote(id)
        }
    }
}

class NoteViewModelFactory(
    private val repository: NoteRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(NoteViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return NoteViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
