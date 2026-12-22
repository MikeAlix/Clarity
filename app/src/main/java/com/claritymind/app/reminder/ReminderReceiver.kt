package com.claritymind.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.claritymind.app.data.SettingsStore
import com.claritymind.app.data.TrackerStore
import com.claritymind.app.domain.ReminderMath
import java.time.Instant
import java.time.ZoneId

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SHOW_CHECK_IN) return

        val app = context.applicationContext
        val config = SettingsStore(app).read().reminders
        if (!config.enabled || TrackerStore.get(app).habits().isEmpty()) {
            ReminderScheduler.cancel(app)
            return
        }

        val now = System.currentTimeMillis()
        val storedTrigger = app.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(SettingsStore.KEY_NEXT_TRIGGER, now)
        val scheduledAt = intent.getLongExtra(ReminderScheduler.EXTRA_SCHEDULED_AT, storedTrigger)

        val zone = ZoneId.systemDefault()
        val localNow = Instant.ofEpochMilli(now).atZone(zone)
        val insideWindow = ReminderMath.inWindow(localNow, config.windowStartMinute, config.windowEndMinute)

        if (insideWindow) {
            CheckInPrompter.promptNext(app)
        } else {
            // A delayed alarm from the end of the window must not leave a stale question behind.
            NotificationHelper.cancel(app)
        }

        ReminderScheduler.onReminderFired(app, scheduledAt)
        NotificationHelper.notifyDataChanged(app)
    }

    companion object {
        const val ACTION_SHOW_CHECK_IN = "com.claritymind.app.action.SHOW_CHECK_IN"
    }
}
