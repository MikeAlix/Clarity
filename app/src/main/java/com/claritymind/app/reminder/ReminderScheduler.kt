package com.claritymind.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.claritymind.app.data.Habit
import com.claritymind.app.data.SettingsStore
import com.claritymind.app.data.TrackerStore
import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMath
import com.claritymind.app.domain.ReminderMode
import kotlin.random.Random

/** Independent alarms: every habit has its own next-trigger time and PendingIntent. */
object ReminderScheduler {
    private const val REQUEST_CODE = 100
    private const val NEXT_PREFIX = "next_trigger_at_"
    const val EXTRA_SCHEDULED_AT = "scheduled_at"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)

    private fun nextKey(habitId: String): String = NEXT_PREFIX + habitId

    fun nextTriggerAt(context: Context, habitId: String): Long? =
        prefs(context).getLong(nextKey(habitId), 0L).takeIf { it > 0L }

    /** Actual next trigger times of all currently enabled habit schedules. */
    fun nextTriggers(context: Context): Map<String, Long> {
        val app = context.applicationContext
        return TrackerStore.get(app).habits()
            .asSequence()
            .filter { it.schedule.enabled }
            .mapNotNull { habit ->
                nextTriggerAt(app, habit.id)?.let { habit.id to it }
            }
            .toMap()
    }

    fun upcoming(context: Context): Pair<Habit, Long>? {
        val app = context.applicationContext
        val next = nextTriggers(app)
        if (next.isEmpty()) return null
        return TrackerStore.get(app).habits()
            .asSequence()
            .mapNotNull { habit -> next[habit.id]?.let { habit to it } }
            .minByOrNull { it.second }
    }

    /** Recomputes the next trigger of one habit from now. */
    fun scheduleFresh(context: Context, habitId: String) {
        val app = context.applicationContext
        val habit = TrackerStore.get(app).habits().firstOrNull { it.id == habitId }
        if (habit == null || !habit.schedule.enabled) {
            cancelHabit(app, habitId, updateStatus = false)
            StatusNotifier.update(app)
            return
        }
        val now = System.currentTimeMillis()
        val next = nextTime(habit.schedule, now, afterFireAt = null)
        setNext(app, habitId, next)
    }

    /**
     * Makes sure every enabled habit has a future alarm without restarting its countdown.
     * Used after boot, app update and whenever the UI refreshes.
     */
    fun ensureScheduled(context: Context) {
        val app = context.applicationContext
        cancelLegacyAlarm(app)
        val store = TrackerStore.get(app)
        val habits = store.habits()
        val activeIds = habits.map { it.id }.toSet()
        val allPrefs = prefs(app).all
        allPrefs.keys
            .filter { it.startsWith(NEXT_PREFIX) }
            .map { it.removePrefix(NEXT_PREFIX) }
            .filter { it !in activeIds }
            .forEach { staleId ->
                cancelAlarm(app, staleId)
                prefs(app).edit().remove(nextKey(staleId)).apply()
                NotificationHelper.cancel(app, staleId)
            }

        val now = System.currentTimeMillis()
        habits.forEach { habit ->
            if (!habit.schedule.enabled) {
                cancelHabit(app, habit.id, updateStatus = false)
                return@forEach
            }
            val stored = nextTriggerAt(app, habit.id)
            if (habit.schedule.mode == ReminderMode.DAILY) {
                // Recompute from local time so timezone and DST changes keep the chosen hour.
                val next = nextTime(habit.schedule, now, afterFireAt = null)
                if (stored != next) prefs(app).edit().putLong(nextKey(habit.id), next).apply()
                setAlarm(app, habit.id, next)
            } else if (stored != null && stored > now) {
                setAlarm(app, habit.id, stored)
            } else {
                val next = nextTime(habit.schedule, now, afterFireAt = null)
                prefs(app).edit().putLong(nextKey(habit.id), next).apply()
                setAlarm(app, habit.id, next)
            }
        }
        StatusNotifier.update(app)
    }

    /** Called when one habit alarm fires. Computes and stores the following trigger for it. */
    fun onReminderFired(context: Context, habitId: String, scheduledAt: Long) {
        val app = context.applicationContext
        val habit = TrackerStore.get(app).habits().firstOrNull { it.id == habitId }
        if (habit == null || !habit.schedule.enabled) {
            cancelHabit(app, habitId, updateStatus = true)
            return
        }
        val next = nextTime(habit.schedule, System.currentTimeMillis(), afterFireAt = scheduledAt)
        setNext(app, habitId, next)
    }

    private fun nextTime(config: ReminderConfig, nowMillis: Long, afterFireAt: Long?): Long {
        return when (config.mode) {
            ReminderMode.DAILY -> ReminderMath.nextDailyTrigger(
                nowMillis = afterFireAt ?: nowMillis,
                dailyMinute = config.dailyMinute,
            )

            ReminderMode.FIXED, ReminderMode.RANDOM -> {
                val delay = ReminderMath.drawDelayMinutes(config, Random.Default)
                if (afterFireAt == null) {
                    ReminderMath.nextTrigger(
                        nowMillis = nowMillis,
                        delayMinutes = delay,
                        startMinute = config.windowStartMinute,
                        endMinute = config.windowEndMinute,
                    )
                } else {
                    ReminderMath.nextAfterFire(
                        scheduledAtMillis = afterFireAt,
                        nowMillis = nowMillis,
                        nextDelayMinutes = delay,
                        startMinute = config.windowStartMinute,
                        endMinute = config.windowEndMinute,
                    )
                }
            }
        }
    }

    private fun setNext(context: Context, habitId: String, triggerAt: Long) {
        val app = context.applicationContext
        prefs(app).edit().putLong(nextKey(habitId), triggerAt).apply()
        setAlarm(app, habitId, triggerAt)
        StatusNotifier.update(app)
    }

    /** Cancels the habit's alarm, pending question and stored trigger. */
    fun cancelHabit(context: Context, habitId: String, updateStatus: Boolean = true) {
        val app = context.applicationContext
        cancelAlarm(app, habitId)
        prefs(app).edit().remove(nextKey(habitId)).apply()
        NotificationHelper.cancel(app, habitId)
        if (updateStatus) StatusNotifier.update(app)
    }

    /** Cancels every scheduled habit timer and removes its pending question notification. */
    fun cancelAll(context: Context) {
        val app = context.applicationContext
        val ids = prefs(app).all.keys
            .filter { it.startsWith(NEXT_PREFIX) }
            .map { it.removePrefix(NEXT_PREFIX) }
            .toSet() + TrackerStore.get(app).habits().map { it.id }
        ids.forEach { habitId ->
            cancelAlarm(app, habitId)
            prefs(app).edit().remove(nextKey(habitId)).apply()
            NotificationHelper.cancel(app, habitId)
        }
        StatusNotifier.update(app)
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
