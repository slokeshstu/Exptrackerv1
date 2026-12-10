package com.expensetracker.autofetch.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.expensetracker.autofetch.data.local.AppPreferences
import com.expensetracker.autofetch.model.TaskEntity
import com.expensetracker.autofetch.receiver.TaskReminderReceiver

object TaskReminderScheduler {

    fun scheduleTaskReminders(context: Context, task: TaskEntity) {
        if (task.isCompleted || !AppPreferences.isTaskRemindersEnabled(context)) {
            cancelTaskReminders(context, task.id)
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val currentTime = System.currentTimeMillis()

        // 1. 15 minutes before due time
        val reminder15MinTime = task.dueDateTime - (15 * 60 * 1000L)
        if (reminder15MinTime > currentTime) {
            val intent = Intent(context, TaskReminderReceiver::class.java).apply {
                action = TaskReminderReceiver.ACTION_REMIND
                putExtra(TaskReminderReceiver.EXTRA_TASK_ID, task.id)
                putExtra(TaskReminderReceiver.EXTRA_TASK_TITLE, task.title)
                putExtra(TaskReminderReceiver.EXTRA_REMINDER_TYPE, "15_MIN")
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                (task.id * 10 + 1).toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setAlarm(alarmManager, reminder15MinTime, pendingIntent)
        }

        // 2. Exact due time
        if (task.dueDateTime > currentTime) {
            val intent = Intent(context, TaskReminderReceiver::class.java).apply {
                action = TaskReminderReceiver.ACTION_REMIND
                putExtra(TaskReminderReceiver.EXTRA_TASK_ID, task.id)
                putExtra(TaskReminderReceiver.EXTRA_TASK_TITLE, task.title)
                putExtra(TaskReminderReceiver.EXTRA_REMINDER_TYPE, "EXACT")
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                (task.id * 10 + 2).toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setAlarm(alarmManager, task.dueDateTime, pendingIntent)
        }
    }

    private fun setAlarm(alarmManager: AlarmManager, triggerAtMillis: Long, pendingIntent: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            try {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } catch (_: Exception) {}
        }
    }

    fun cancelTaskReminders(context: Context, taskId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val intent15 = Intent(context, TaskReminderReceiver::class.java).apply {
            action = TaskReminderReceiver.ACTION_REMIND
            putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId)
        }
        val pi15 = PendingIntent.getBroadcast(
            context,
            (taskId * 10 + 1).toInt(),
            intent15,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi15)

        val intentExact = Intent(context, TaskReminderReceiver::class.java).apply {
            action = TaskReminderReceiver.ACTION_REMIND
            putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId)
        }
        val piExact = PendingIntent.getBroadcast(
            context,
            (taskId * 10 + 2).toInt(),
            intentExact,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(piExact)
    }
}
