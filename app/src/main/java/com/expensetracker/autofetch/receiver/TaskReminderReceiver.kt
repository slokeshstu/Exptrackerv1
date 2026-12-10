package com.expensetracker.autofetch.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.expensetracker.autofetch.MainActivity
import com.expensetracker.autofetch.ExpenseApplication
import com.expensetracker.autofetch.data.local.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TaskReminderReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        const val ACTION_REMIND = "com.expensetracker.autofetch.ACTION_REMIND"
        const val ACTION_COMPLETE = "com.expensetracker.autofetch.ACTION_COMPLETE"
        const val ACTION_POSTPONE = "com.expensetracker.autofetch.ACTION_POSTPONE"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_REMINDER_TYPE = "extra_reminder_type"

        const val CHANNEL_ID = "TASK_REMINDER_CHANNEL"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId == -1L) return

        val title = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Task Reminder"

        when (intent.action) {
            ACTION_COMPLETE -> {
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.cancel(taskId.toInt())

                scope.launch {
                    try {
                        val app = context.applicationContext as ExpenseApplication
                        val task = app.database.taskDao().getTaskById(taskId)
                        app.taskRepository.updateTaskCompletion(taskId, true, task)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
            ACTION_POSTPONE -> {
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.cancel(taskId.toInt())

                scope.launch {
                    try {
                        val app = context.applicationContext as ExpenseApplication
                        val task = app.database.taskDao().getTaskById(taskId)
                        val newDue = System.currentTimeMillis() + (60 * 60 * 1000L)
                        if (task != null) {
                            app.taskRepository.postponeTask(task, newDue)
                        } else {
                            app.database.taskDao().postponeTask(taskId, newDue)
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
            else -> {
                if (AppPreferences.isTaskRemindersEnabled(context)) {
                    showNotification(context, taskId, title)
                }
            }
        }
    }

    private fun showNotification(context: Context, taskId: Long, title: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Task Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for due tasks and reminders"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            taskId.toInt(),
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = Intent(context, TaskReminderReceiver::class.java).apply {
            action = ACTION_COMPLETE
            putExtra(EXTRA_TASK_ID, taskId)
        }
        val completePendingIntent = PendingIntent.getBroadcast(
            context,
            (taskId * 100 + 1).toInt(),
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val postponeIntent = Intent(context, TaskReminderReceiver::class.java).apply {
            action = ACTION_POSTPONE
            putExtra(EXTRA_TASK_ID, taskId)
        }
        val postponePendingIntent = PendingIntent.getBroadcast(
            context,
            (taskId * 100 + 2).toInt(),
            postponeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_agenda)
            .setContentTitle("Task Due: $title")
            .setContentText("Tap to view or take action on your task.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(android.R.drawable.checkbox_on_background, "✓ Complete", completePendingIntent)
            .addAction(android.R.drawable.ic_menu_recent_history, "⏰ Postpone +1 Hr", postponePendingIntent)
            .build()

        notificationManager.notify(taskId.toInt(), notification)
    }
}
