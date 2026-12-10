package com.expensetracker.autofetch.data.repository

import android.content.Context
import com.expensetracker.autofetch.data.local.TaskDao
import com.expensetracker.autofetch.data.reminder.TaskReminderScheduler
import com.expensetracker.autofetch.model.TaskEntity
import kotlinx.coroutines.flow.Flow

class TaskRepository(
    private val taskDao: TaskDao,
    private val context: Context
) {
    val allTasks: Flow<List<TaskEntity>> = taskDao.getAllTasks()

    suspend fun insertTask(task: TaskEntity): Long {
        val id = taskDao.insertTask(task)
        val inserted = task.copy(id = id)
        TaskReminderScheduler.scheduleTaskReminders(context, inserted)
        return id
    }

    suspend fun updateTask(task: TaskEntity) {
        taskDao.updateTask(task)
        TaskReminderScheduler.scheduleTaskReminders(context, task)
    }

    suspend fun deleteTask(taskId: Long) {
        TaskReminderScheduler.cancelTaskReminders(context, taskId)
        taskDao.deleteTask(taskId)
    }

    suspend fun updateTaskCompletion(taskId: Long, isCompleted: Boolean, task: TaskEntity?) {
        val currentTask = task ?: taskDao.getTaskById(taskId)
        taskDao.updateTaskCompletion(taskId, isCompleted)
        if (isCompleted) {
            TaskReminderScheduler.cancelTaskReminders(context, taskId)
            // If the task is recurring, automatically schedule the next occurrence
            if (currentTask != null && currentTask.recurrence != "NONE") {
                val nextDueDate = calculateNextDueDate(currentTask.dueDateTime, currentTask.recurrence)
                val nextTask = currentTask.copy(
                    id = 0,
                    dueDateTime = nextDueDate,
                    isCompleted = false,
                    hasReminderFired = false
                )
                insertTask(nextTask)
            }
        } else if (currentTask != null) {
            TaskReminderScheduler.scheduleTaskReminders(context, currentTask.copy(isCompleted = false))
        }
    }

    suspend fun postponeTask(task: TaskEntity, newDueDateTime: Long) {
        taskDao.postponeTask(task.id, newDueDateTime)
        val updated = task.copy(dueDateTime = newDueDateTime, hasReminderFired = false)
        TaskReminderScheduler.scheduleTaskReminders(context, updated)
    }

    companion object {
        fun calculateNextDueDate(currentDueTime: Long, recurrence: String): Long {
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = currentDueTime }
            val now = System.currentTimeMillis()

            val parts = recurrence.split(":")
            val baseType = parts[0].uppercase()

            do {
                when (baseType) {
                    "DAILY" -> cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                    "WEEKLY" -> {
                        cal.add(java.util.Calendar.WEEK_OF_YEAR, 1)
                        if (parts.size >= 2) {
                            val targetDayOfWeek = parts[1].toIntOrNull()
                            if (targetDayOfWeek != null) {
                                cal.set(java.util.Calendar.DAY_OF_WEEK, targetDayOfWeek)
                            }
                        }
                    }
                    "MONTHLY" -> {
                        val targetDay = if (parts.size >= 2) parts[1].toIntOrNull() else cal.get(java.util.Calendar.DAY_OF_MONTH)
                        cal.add(java.util.Calendar.MONTH, 1)
                        if (targetDay != null) {
                            val maxDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                            cal.set(java.util.Calendar.DAY_OF_MONTH, minOf(targetDay, maxDay))
                        }
                    }
                    "YEARLY" -> {
                        val targetMonth = if (parts.size >= 3) parts[1].toIntOrNull() else cal.get(java.util.Calendar.MONTH)
                        val targetDay = if (parts.size >= 3) parts[2].toIntOrNull() else cal.get(java.util.Calendar.DAY_OF_MONTH)
                        cal.add(java.util.Calendar.YEAR, 1)
                        if (targetMonth != null && targetDay != null) {
                            cal.set(java.util.Calendar.MONTH, targetMonth)
                            val maxDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                            cal.set(java.util.Calendar.DAY_OF_MONTH, minOf(targetDay, maxDay))
                        }
                    }
                    else -> return currentDueTime
                }
            } while (cal.timeInMillis <= now)

            return cal.timeInMillis
        }
    }
}
