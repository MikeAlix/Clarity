package com.claritymind.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.claritymind.app.data.SettingsStore
import com.claritymind.app.data.TrackerStore
import com.claritymind.app.domain.ReminderMath
import kotlin.random.Random

object ReminderScheduler {
    private const val REQUEST_CODE = 100
    const val EXTRA_SCHEDULED_AT = "scheduled_at"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Recomputes the next trigger from "now". Used after settings change.
     * Disables the alarm when reminders are switched off.
     */
    fun scheduleFresh(context: Context) {
        val app = context.applicationContext
        val config = SettingsStore(app).read().reminders
        if (!config.enabled || TrackerStore.get(app).habits().isEmpty()) {
            cancel(app)
            return
        }
        val now = System.currentTimeMillis()
        val delay = ReminderMath.drawDelayMinutes(config, Random.Default)
        val next = ReminderMath.nextTrigger(
            nowMillis = now,
            delayMinutes = delay,
            startMinute = config.windowStartMinute,
            endMinute = config.windowEndMinute,
        )
        setNext(app, next)
    }

    /**
     * Makes sure an alarm exists without restarting the current countdown (used when the app is
     * opened or the device boots). A stored trigger in the past is replaced by a fresh one.
     */
    fun ensureScheduled(context: Context) {
        val app = context.applicationContext
        val config = SettingsStore(app).read().reminders
        if (!config.enabled || TrackerStore.get(app).habits().isEmpty()) {
            cancel(app)
            return
        }
        val now = System.currentTimeMillis()
        val stored = prefs(app).getLong(SettingsStore.KEY_NEXT_TRIGGER, -1L)
        if (stored > now) {
            setAlarm(app, stored)
        } else {
            scheduleFresh(app)
        }
        StatusNotifier.update(app)
    }

    /** Called when the alarm has fired. Computes and stores the following trigger. */
    fun onReminderFired(context: Context, scheduledAt: Long) {
        val app = context.applicationContext
        val config = SettingsStore(app).read().reminders
        if (!config.enabled || TrackerStore.get(app).habits().isEmpty()) {
            cancel(app)
            return
        }
        val now = System.currentTimeMillis()
        val delay = ReminderMath.drawDelayMinutes(config, Random.Default)
        val next = ReminderMath.nextAfterFire(
            scheduledAtMillis = scheduledAt,
            nowMillis = now,
            nextDelayMinutes = delay,
            startMinute = config.windowStartMinute,
            endMinute = config.windowEndMinute,
        )
        setNext(app, next)
    }

    fun setNext(context: Context, triggerAt: Long) {
        val app = context.applicationContext
        prefs(app).edit().putLong(SettingsStore.KEY_NEXT_TRIGGER, triggerAt).apply()
        setAlarm(app, triggerAt)
        StatusNotifier.update(app)
    }

    /** Cancels the alarm and forgets the stored trigger. */
    fun cancel(context: Context) {
        val app = context.applicationContext
        cancelAlarm(app)
        prefs(app).edit().remove(SettingsStore.KEY_NEXT_TRIGGER).apply()
        StatusNotifier.update(app)
    }

    private fun setAlarm(context: Context, triggerAt: Long) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(context, triggerAt)
        try {
            // Inexact on purpose: no SCHEDULE_EXACT_ALARM permission needed, battery friendly.
            // Android may delay delivery by a few minutes while the device is in Doze.
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } catch (_: SecurityException) {
            manager.set(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    private fun cancelAlarm(context: Context) {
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

    private fun pendingIntent(context: Context, triggerAt: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_SHOW_CHECK_IN
                putExtra(EXTRA_SCHEDULED_AT, triggerAt)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
