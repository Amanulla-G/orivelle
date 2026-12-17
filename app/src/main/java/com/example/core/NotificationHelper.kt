package com.example.core

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.example.MainActivity
import com.example.R
import com.example.data.model.LifeReminder
import org.json.JSONObject

object NotificationHelper {
    private const val CHANNEL_ID = "orivelle_life_channel"
    private const val CHANNEL_NAME = "ORIVELLE Reminders & Intelligence"
    private const val REMINDER_PREFS = "orivelle_reminders_prefs"
    private const val DELIVERED_IDS_KEY = "__delivered_ids__"
    private const val MAX_DELIVERED_HISTORY = 200

    const val EXTRA_NAV_ROUTE = "orivelle_nav_route"
    const val EXTRA_REMINDER_ID = "orivelle_reminder_id"
    const val EXTRA_REMINDER_TITLE = "orivelle_reminder_title"
    const val EXTRA_REMINDER_BODY = "orivelle_reminder_body"
    const val ROUTE_PLANNER = "planner"

    fun stableNotificationId(key: String): Int {
        if (key.isBlank()) return 1001
        var hash = 0x811c9dc5.toInt()
        for (ch in key) {
            hash = hash xor ch.code
            hash *= 0x01000193
        }
        val positive = hash and 0x7fffffff
        return if (positive == 0) 1001 else positive
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Deadlines, reminders, and document intelligence updates"
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postLocalNotification(
        context: Context,
        id: Int,
        title: String,
        body: String,
        targetRoute: String = ROUTE_PLANNER
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_ROUTE, targetRoute)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            id,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked mid-flight; ignore safely
        }
    }

    fun scheduleReminder(
        context: Context,
        reminderId: String,
        title: String,
        body: String,
        triggerAtMillis: Long,
        forceReschedule: Boolean = false
    ) {
        if (reminderId.isBlank()) return
        val appContext = context.applicationContext
        if (forceReschedule) {
            clearDeliveredMarker(appContext, reminderId)
        }
        val now = System.currentTimeMillis()
        if (triggerAtMillis <= now) {
            if (!hasReminderDelivered(appContext, reminderId)) {
                postLocalNotification(
                    context = appContext,
                    id = stableNotificationId(reminderId),
                    title = title,
                    body = body.ifBlank { "Scheduled ORIVELLE reminder" },
                    targetRoute = ROUTE_PLANNER
                )
                markReminderDelivered(appContext, reminderId)
            }
            removeStoredReminder(appContext, reminderId)
            return
        }

        saveStoredReminder(appContext, reminderId, title, body, triggerAtMillis)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(appContext, reminderId, title, body)

        // Uses battery-friendly inexact alarm API (no SCHEDULE_EXACT_ALARM Play restriction)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }

    fun cancelReminder(context: Context, reminderId: String) {
        if (reminderId.isBlank()) return
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val pendingIntent = buildAlarmPendingIntent(appContext, reminderId, "", "")
        alarmManager?.cancel(pendingIntent)
        pendingIntent.cancel()
        removeStoredReminder(appContext, reminderId)
    }

    fun cancelAllScheduledReminders(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        prefs.all.keys
            .filter { it != DELIVERED_IDS_KEY }
            .forEach { reminderId ->
                val pi = buildAlarmPendingIntent(appContext, reminderId, "", "")
                alarmManager?.cancel(pi)
                pi.cancel()
            }
        prefs.edit { clear() }
    }

    fun reconcileReminders(
        context: Context,
        reminders: List<LifeReminder>,
        notificationsEnabled: Boolean
    ) {
        val appContext = context.applicationContext
        if (!notificationsEnabled) {
            reminders.forEach { cancelReminder(appContext, it.id) }
            return
        }
        val now = System.currentTimeMillis()
        reminders.forEach { rem ->
            if (rem.id.isBlank()) return@forEach
            if (!rem.enabled || rem.delivered) {
                cancelReminder(appContext, rem.id)
            } else if (rem.triggerAtMillis > now) {
                scheduleReminder(
                    context = appContext,
                    reminderId = rem.id,
                    title = rem.title,
                    body = rem.message.ifBlank { "Scheduled for ${rem.triggerDateLabel}" },
                    triggerAtMillis = rem.triggerAtMillis
                )
            }
        }
    }

    fun rescheduleStoredReminders(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val staleWindowMs = 24L * 3_600_000L
        prefs.all.entries
            .filter { it.key != DELIVERED_IDS_KEY }
            .forEach { (reminderId, raw) ->
                val json = (raw as? String)?.let { runCatching { JSONObject(it) }.getOrNull() }
                if (json == null) {
                    removeStoredReminder(appContext, reminderId)
                    return@forEach
                }
                val triggerAt = json.optLong("triggerAtMillis", 0L)
                val title = json.optString("title", "ORIVELLE Reminder")
                val body = json.optString("body", "")
                when {
                    triggerAt <= now && (now - triggerAt) <= staleWindowMs -> {
                        if (!hasReminderDelivered(appContext, reminderId)) {
                            postLocalNotification(
                                appContext,
                                stableNotificationId(reminderId),
                                title,
                                body.ifBlank { "Reminder due" }
                            )
                            markReminderDelivered(appContext, reminderId)
                        }
                        removeStoredReminder(appContext, reminderId)
                    }
                    triggerAt > now -> {
                        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                        val pi = buildAlarmPendingIntent(appContext, reminderId, title, body)
                        alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    }
                    else -> removeStoredReminder(appContext, reminderId)
                }
            }
    }

    internal fun hasReminderDelivered(context: Context, reminderId: String): Boolean {
        if (reminderId.isBlank()) return false
        val prefs = context.applicationContext.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(DELIVERED_IDS_KEY, emptySet()).orEmpty()
        return reminderId in existing
    }

    internal fun markReminderDelivered(context: Context, reminderId: String) {
        if (reminderId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)
        val updated = prefs.getStringSet(DELIVERED_IDS_KEY, emptySet()).orEmpty().toMutableList()
        updated.remove(reminderId)
        updated.add(reminderId)
        val trimmed = if (updated.size > MAX_DELIVERED_HISTORY) {
            updated.takeLast(MAX_DELIVERED_HISTORY).toSet()
        } else {
            updated.toSet()
        }
        prefs.edit { putStringSet(DELIVERED_IDS_KEY, trimmed) }
    }

    internal fun clearDeliveredMarker(context: Context, reminderId: String) {
        if (reminderId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(DELIVERED_IDS_KEY, emptySet()).orEmpty()
        if (reminderId in existing) {
            prefs.edit { putStringSet(DELIVERED_IDS_KEY, existing - reminderId) }
        }
    }

    internal fun removeStoredReminder(context: Context, reminderId: String) {
        context.applicationContext
            .getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)
            .edit { remove(reminderId) }
    }

    private fun saveStoredReminder(
        context: Context,
        reminderId: String,
        title: String,
        body: String,
        triggerAtMillis: Long
    ) {
        val payload = JSONObject()
            .put("title", title)
            .put("body", body)
            .put("triggerAtMillis", triggerAtMillis)
            .toString()
        context.applicationContext
            .getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)
            .edit { putString(reminderId, payload) }
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        reminderId: String,
        title: String,
        body: String
    ): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = "com.example.ACTION_FIRE_REMINDER"
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_REMINDER_TITLE, title)
            putExtra(EXTRA_REMINDER_BODY, body)
        }
        return PendingIntent.getBroadcast(
            context,
            stableNotificationId(reminderId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
