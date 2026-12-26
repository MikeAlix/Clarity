package com.claritymind.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.UUID

class AnswerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val yes = when (intent.action) {
            NotificationHelper.ACTION_ANSWER_YES -> true
            NotificationHelper.ACTION_ANSWER_NO -> false
            else -> return
        }
        val app = context.applicationContext
        val habitId = intent.getStringExtra(NotificationHelper.EXTRA_HABIT_ID)
        if (habitId == null) {
            // A question left over from an older app version has no habit id.
            NotificationHelper.cancelLegacy(app)
            return
        }
        val state = NativeStateStore.load(app)
        if (state.habits.none { it.id == habitId }) {
            NotificationHelper.cancel(app, habitId)
            return
        }
        val entry = NativeCheckIn(
            id = UUID.randomUUID().toString(),
            habitId = habitId,
            timestamp = System.currentTimeMillis(),
            yes = yes,
        )
        val updated = state.copy(checkIns = (state.checkIns + entry).sortedByDescending { it.timestamp })
        NativeStateStore.writeState(app, updated)
        NotificationHelper.cancel(app, habitId)
        NotificationHelper.notifyDataChanged(app)
    }
}
