package com.claritymind.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.claritymind.app.data.CheckIn
import com.claritymind.app.data.TrackerStore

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
        val store = TrackerStore.get(app)
        if (store.habits().none { it.id == habitId }) {
            NotificationHelper.cancel(app, habitId)
            return
        }
        store.addCheckIn(
            CheckIn(
                habitId = habitId,
                timestamp = System.currentTimeMillis(),
                yes = yes,
            ),
        )
        NotificationHelper.cancel(app, habitId)
        StatusNotifier.update(app)
        NotificationHelper.notifyDataChanged(app)
    }
}
