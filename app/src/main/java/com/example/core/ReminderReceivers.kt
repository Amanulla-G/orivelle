package com.example.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val reminderId = intent.getStringExtra(NotificationHelper.EXTRA_REMINDER_ID).orEmpty()
        if (reminderId.isNotBlank() && NotificationHelper.hasReminderDelivered(context, reminderId)) {
            NotificationHelper.removeStoredReminder(context, reminderId)
            return
        }

        val title = intent.getStringExtra(NotificationHelper.EXTRA_REMINDER_TITLE)
            ?.ifBlank { "ORIVELLE Reminder" }
            ?: "ORIVELLE Reminder"
        val body = intent.getStringExtra(NotificationHelper.EXTRA_REMINDER_BODY)
            ?.ifBlank { "Tap to open Life Planner" }
            ?: "Tap to open Life Planner"

        val notifId = if (reminderId.isNotBlank()) {
            NotificationHelper.stableNotificationId(reminderId)
        } else {
            NotificationHelper.stableNotificationId(title)
        }

        NotificationHelper.postLocalNotification(
            context = context,
            id = notifId,
            title = title,
            body = body,
            targetRoute = NotificationHelper.ROUTE_PLANNER
        )
        if (reminderId.isNotBlank()) {
            NotificationHelper.markReminderDelivered(context, reminderId)
            NotificationHelper.removeStoredReminder(context, reminderId)
        }
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            NotificationHelper.rescheduleStoredReminders(context)
        }
    }
}
