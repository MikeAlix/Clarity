package com.claritymind.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        NotificationHelper.cancelLegacy(app)
        ReminderScheduler.cancelLegacyAlarm(app)
        ReminderScheduler.ensureScheduled(app)
    }
}
