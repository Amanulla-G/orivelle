package com.example.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val reminderId = intent.getStringExtra(NotificationHelper.EXTRA_REMINDER_ID).orEmpty()
        val title = intent.getStringExtra(NotificationHelper.EXTRA_REMINDER_TITLE)
            ?.ifBlank { "ORIVELLE Reminder" }
            ?: "ORIVELLE Reminder"
        val body = intent.getStringExtra(NotificationHelper.EXTRA_REMINDER_BODY)
            ?.ifBlank { "Tap to open Life Planner" }
            ?: "Tap to open Life Planner"

        NotificationHelper.postLocalNotification(
            context = context,
            id = if (reminderId.isNotBlank()) reminderId.hashCode() else title.hashCode(),
            title = title,
            body = body,
            targetRoute = NotificationHelper.ROUTE_PLANNER
        )
        if (reminderId.isNotBlank()) {
            NotificationHelper.removeStoredReminder(context, reminderId)
        }
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            NotificationHelper.rescheduleStoredReminders(context)
        }
    }
}
