package com.claritymind.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Independent alarms: every habit has its own trigger time, PendingIntent and question.
 * The schedule source is the JSON state written by Flutter (or by AnswerReceiver).
 */
object ReminderScheduler {
    private const val REQUEST_CODE = 100
    private const val NEXT_PREFIX = "next_trigger_at_"
    private const val PREFS_NAME = "clarity_prefs"
    const val EXTRA_SCHEDULED_AT = "scheduled_at"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun nextKey(habitId: String): String = NEXT_PREFIX + habitId

    fun nextTriggerAt(context: Context, habitId: String): Long? =
        prefs(context).getLong(nextKey(habitId), 0L).takeIf { it > 0L }

    /**
     * Ensures every enabled habit has a future alarm without restarting fixed/random countdowns.
     * Daily reminders are recomputed from local time so DST and timezone changes keep the hour.
     */
    fun syncFromState(context: Context, state: NativeState): Map<String, Long> {
        val app = context.applicationContext
        cancelLegacyAlarm(app)
        val preferences = prefs(app)
        val activeIds = state.habits.map { it.id }.toSet()
        preferences.all.keys
            .filter { it.startsWith(NEXT_PREFIX) }
            .map { it.removePrefix(NEXT_PREFIX) }
            .filter { it !in activeIds }
            .forEach { staleId ->
                cancelAlarm(app, staleId)
                preferences.edit().remove(nextKey(staleId)).apply()
                NotificationHelper.cancel(app, staleId)
            }

        val now = System.currentTimeMillis()
        val nextTriggers = linkedMapOf<String, Long>()
        state.habits.forEach { habit ->
            if (!habit.schedule.enabled) {
                cancelHabit(app, habit.id)
                return@forEach
            }
            val stored = nextTriggerAt(app, habit.id)
            val next = if (habit.schedule.mode.equals("DAILY", ignoreCase = true)) {
                NativeReminderMath.nextTime(habit.schedule, now)
            } else if (stored != null && stored > now) {
                stored
            } else {
                NativeReminderMath.nextTime(habit.schedule, now)
            }
            if (stored != next) preferences.edit().putLong(nextKey(habit.id), next).apply()
            setAlarm(app, habit.id, next)
            nextTriggers[habit.id] = next
        }
        return nextTriggers
    }

    fun ensureScheduled(context: Context): Map<String, Long> {
        val app = context.applicationContext
        return syncFromState(app, NativeStateStore.load(app))
    }

    /** Called when one habit alarm fires. Computes and stores the following trigger for it. */
    fun onReminderFired(context: Context, habitId: String, scheduledAt: Long): Long? {
        val app = context.applicationContext
        val habit = NativeStateStore.load(app).habits.firstOrNull { it.id == habitId }
        if (habit == null || !habit.schedule.enabled) {
            cancelHabit(app, habitId)
            return null
        }
        val next = NativeReminderMath.nextTime(habit.schedule, System.currentTimeMillis(), afterFireAt = scheduledAt)
        prefs(app).edit().putLong(nextKey(habitId), next).apply()
        setAlarm(app, habitId, next)
        return next
    }

    /** Cancels the habit's alarm, pending question and stored trigger. */
    fun cancelHabit(context: Context, habitId: String) {
        val app = context.applicationContext
        cancelAlarm(app, habitId)
        prefs(app).edit().remove(nextKey(habitId)).apply()
        NotificationHelper.cancel(app, habitId)
    }

    /** Cancels every scheduled habit timer and removes its pending question notification. */
    fun cancelAll(context: Context) {
        val app = context.applicationContext
        val ids = prefs(app).all.keys
            .filter { it.startsWith(NEXT_PREFIX) }
            .map { it.removePrefix(NEXT_PREFIX) }
            .toSet()
        ids.forEach { habitId -> cancelHabit(app, habitId) }
    }

    private fun setAlarm(context: Context, habitId: String, triggerAt: Long) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(context, habitId, triggerAt)
        try {
            // Inexact on purpose: no SCHEDULE_EXACT_ALARM permission needed, battery friendly.
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } catch (_: SecurityException) {
            manager.set(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    private fun cancelAlarm(context: Context, habitId: String) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            alarmIntent(context, habitId, triggerAt = null),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pending != null) {
            manager.cancel(pending)
            pending.cancel()
        }
    }

    /** Cancels the single global alarm used by Clarity 2.0 and older. */
    fun cancelLegacyAlarm(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_SHOW_CHECK_IN),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pending != null) {
            manager.cancel(pending)
            pending.cancel()
        }
    }

    private fun pendingIntent(context: Context, habitId: String, triggerAt: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            alarmIntent(context, habitId, triggerAt),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun alarmIntent(context: Context, habitId: String, triggerAt: Long?): Intent =
        Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SHOW_CHECK_IN
            data = Uri.parse("clarity://reminder/$habitId")
            putExtra(NotificationHelper.EXTRA_HABIT_ID, habitId)
            if (triggerAt != null) putExtra(EXTRA_SCHEDULED_AT, triggerAt)
        }
}
