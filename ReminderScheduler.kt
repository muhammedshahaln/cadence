package com.example.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.R
import com.example.data.ActivityBlock
import com.example.data.DateKeys
import com.example.data.ReminderItem
import com.example.data.WeekdayCode
import java.util.Calendar

object ReminderScheduler {
    const val CHANNEL_ID = "cadence_reminders"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun scheduleActivity(context: Context, activity: ActivityBlock) {
        val requestCode = ("activity_${activity.id}").hashCode()
        if (!activity.reminderEnabled || activity.completed || activity.id.isBlank()) {
            cancel(context, requestCode)
            return
        }
        val cal = DateKeys.parseCalendar(activity.dateKey).apply {
            set(Calendar.HOUR_OF_DAY, activity.hour.toInt().coerceIn(0, 23))
            set(Calendar.MINUTE, activity.minute.toInt().coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= System.currentTimeMillis()) {
            cancel(context, requestCode)
            return
        }
        val subtitle = activity.notes.ifBlank {
            "${DateKeys.formatDuration(activity.durationMinutes)} · ${activity.categoryEnum.label}"
        }
        scheduleAt(context, requestCode, cal.timeInMillis, activity.title, subtitle)
    }

    fun cancelActivity(context: Context, activityId: String) {
        cancel(context, ("activity_$activityId").hashCode())
    }

    fun scheduleReminder(context: Context, reminder: ReminderItem) {
        val requestCode = ("reminder_${reminder.id}").hashCode()
        if (!reminder.enabled || reminder.id.isBlank()) {
            cancel(context, requestCode)
            return
        }
        val nextTrigger = computeNextTriggerMillis(reminder) ?: run {
            cancel(context, requestCode)
            return
        }
        val message = reminder.note.ifBlank {
            "Scheduled ritual at ${DateKeys.formatTime12h(reminder.hour.toInt(), reminder.minute.toInt())}"
        }
        scheduleAt(context, requestCode, nextTrigger, reminder.title, message)
    }

    fun cancelReminder(context: Context, reminderId: String) {
        cancel(context, ("reminder_$reminderId").hashCode())
    }

    private fun computeNextTriggerMillis(reminder: ReminderItem): Long? {
        val now = Calendar.getInstance()
        if (reminder.linkedDateKey.isNotBlank()) {
            val cal = DateKeys.parseCalendar(reminder.linkedDateKey).apply {
                set(Calendar.HOUR_OF_DAY, reminder.hour.toInt().coerceIn(0, 23))
                set(Calendar.MINUTE, reminder.minute.toInt().coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis.takeIf { it > now.timeInMillis }
        }
        val allowedDays = reminder.repeatDays.mapNotNull { code ->
            WeekdayCode.entries.firstOrNull { it.name == code }?.calendarDay
        }.toSet().ifEmpty { WeekdayCode.entries.map { it.calendarDay }.toSet() }

        for (offset in 0..7) {
            val candidate = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, reminder.hour.toInt().coerceIn(0, 23))
                set(Calendar.MINUTE, reminder.minute.toInt().coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (candidate.get(Calendar.DAY_OF_WEEK) in allowedDays &&
                candidate.timeInMillis > now.timeInMillis
            ) {
                return candidate.timeInMillis
            }
        }
        return null
    }

    private fun scheduleAt(
        context: Context,
        requestCode: Int,
        triggerAtMillis: Long,
        title: String,
        message: String
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_MESSAGE, message)
            putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }

    private fun cancel(context: Context, requestCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }
}
