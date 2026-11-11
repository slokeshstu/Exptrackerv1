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
        taskDao.updateTaskCompletion(taskId, isCompleted)
        if (isCompleted) {
            TaskReminderScheduler.cancelTaskReminders(context, taskId)
        } else if (task != null) {
            TaskReminderScheduler.scheduleTaskReminders(context, task.copy(isCompleted = false))
        }
    }

    suspend fun postponeTask(task: TaskEntity, newDueDateTime: Long) {
        taskDao.postponeTask(task.id, newDueDateTime)
        val updated = task.copy(dueDateTime = newDueDateTime, hasReminderFired = false)
        TaskReminderScheduler.scheduleTaskReminders(context, updated)
    }
}
