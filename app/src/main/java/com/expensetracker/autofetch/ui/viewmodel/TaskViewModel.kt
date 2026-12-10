package com.expensetracker.autofetch.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.expensetracker.autofetch.data.repository.TaskRepository
import com.expensetracker.autofetch.model.TaskEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TaskUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val allTasks: List<TaskEntity> = emptyList(),
    val selectedFilter: String = "Upcoming", // "Upcoming", "Overdue", "Completed"
    val searchQuery: String = ""
)

class TaskViewModel(
    private val repository: TaskRepository
) : ViewModel() {

    private val selectedFilterFlow = MutableStateFlow("Upcoming")
    private val searchQueryFlow = MutableStateFlow("")

    val uiState: StateFlow<TaskUiState> = combine(
        repository.allTasks,
        selectedFilterFlow,
        searchQueryFlow
    ) { tasks, filter, query ->
        val currentTime = System.currentTimeMillis()
        val filtered = tasks.filter { task ->
            val matchesQuery = task.title.contains(query, ignoreCase = true) ||
                    task.description.contains(query, ignoreCase = true)

            val matchesFilter = when (filter) {
                "Upcoming" -> !task.isCompleted && task.dueDateTime >= currentTime
                "Overdue" -> !task.isCompleted && task.dueDateTime < currentTime
                "Completed" -> task.isCompleted
                else -> true
            }
            matchesQuery && matchesFilter
        }
        TaskUiState(
            tasks = filtered,
            allTasks = tasks,
            selectedFilter = filter,
            searchQuery = query
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TaskUiState()
    )

    fun setFilter(filter: String) {
        selectedFilterFlow.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun addTask(
        title: String,
        description: String,
        dueDateTime: Long,
        priority: String,
        recurrence: String = "NONE"
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val task = TaskEntity(
                title = title,
                description = description,
                dueDateTime = dueDateTime,
                priority = priority.ifBlank { "MEDIUM" },
                recurrence = recurrence.ifBlank { "NONE" },
                isCompleted = false,
                hasReminderFired = false
            )
            repository.insertTask(task)
        }
    }

    fun updateTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.updateTask(task)
        }
    }

    fun updateTaskCompletion(task: TaskEntity, isCompleted: Boolean) {
        viewModelScope.launch {
            repository.updateTaskCompletion(task.id, isCompleted, task)
        }
    }

    fun postponeTask(task: TaskEntity, newDueDateTime: Long) {
        viewModelScope.launch {
            repository.postponeTask(task, newDueDateTime)
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
        }
    }
}

class TaskViewModelFactory(
    private val repository: TaskRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TaskViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TaskViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
