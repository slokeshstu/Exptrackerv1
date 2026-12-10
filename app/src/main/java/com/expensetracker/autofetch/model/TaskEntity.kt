package com.expensetracker.autofetch.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val dueDateTime: Long,
    val isCompleted: Boolean = false,
    val priority: String = "MEDIUM", // "LOW", "MEDIUM", "HIGH"
    val hasReminderFired: Boolean = false,
    val recurrence: String = "NONE" // "NONE", "DAILY", "WEEKLY", "MONTHLY", "YEARLY"
)
