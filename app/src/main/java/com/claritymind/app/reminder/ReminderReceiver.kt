package com.claritymind.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.claritymind.app.data.TrackerStore
import com.claritymind.app.domain.ReminderMath
import com.claritymind.app.domain.ReminderMode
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

        val habit = TrackerStore.get(app).habits().firstOrNull { it.id == habitId }
        if (habit == null || !habit.schedule.enabled) {
            ReminderScheduler.cancelHabit(app, habitId)
            return
        }

        val now = System.currentTimeMillis()
        val storedTrigger = ReminderScheduler.nextTriggerAt(app, habitId) ?: now
        val scheduledAt = intent.getLongExtra(ReminderScheduler.EXTRA_SCHEDULED_AT, storedTrigger)
        val config = habit.schedule
        val insideWindow = if (config.mode == ReminderMode.DAILY) {
            true
        } else {
            val localNow = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
            ReminderMath.inWindow(localNow, config.windowStartMinute, config.windowEndMinute)
        }

        if (insideWindow) {
            NotificationHelper.showCheckIn(app, habit)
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
