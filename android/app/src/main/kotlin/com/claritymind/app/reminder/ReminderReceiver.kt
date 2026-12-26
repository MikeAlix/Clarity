package com.claritymind.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.Instant
import java.time.ZoneId

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SHOW_CHECK_IN) return

        val app = context.applicationContext
        val habitId = intent.getStringExtra(NotificationHelper.EXTRA_HABIT_ID)
        if (habitId == null) {
            NotificationHelper.cancelLegacy(app)
            ReminderScheduler.cancelLegacyAlarm(app)
            return
        }

        val state = NativeStateStore.load(app)
        val habit = state.habits.firstOrNull { it.id == habitId }
        if (habit == null || !habit.schedule.enabled) {
            ReminderScheduler.cancelHabit(app, habitId)
            return
        }

        val now = System.currentTimeMillis()
        val storedTrigger = ReminderScheduler.nextTriggerAt(app, habitId) ?: now
        val scheduledAt = intent.getLongExtra(ReminderScheduler.EXTRA_SCHEDULED_AT, storedTrigger)
        val schedule = habit.schedule
        val insideWindow = if (schedule.mode.equals("DAILY", ignoreCase = true)) {
            true
        } else {
            val localNow = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
            NativeReminderMath.inWindow(
                localNow.hour * 60 + localNow.minute,
                schedule.windowStartMinute,
                schedule.windowEndMinute,
            )
        }

        if (insideWindow) {
            NotificationHelper.showCheckIn(app, habit, state.settings.language)
        } else {
            // A delayed alarm from the end of the window must not leave a stale question behind.
            NotificationHelper.cancel(app, habitId)
        }

        ReminderScheduler.onReminderFired(app, habitId, scheduledAt)
        NotificationHelper.notifyDataChanged(app)
    }

    companion object {
        const val ACTION_SHOW_CHECK_IN = "com.claritymind.app.action.SHOW_CHECK_IN"
    }
}
