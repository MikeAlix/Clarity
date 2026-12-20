package com.claritymind.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.claritymind.app.data.Answer
import com.claritymind.app.data.AnswerStore

class AnswerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val sober = when (intent.action) {
            NotificationHelper.ACTION_ANSWER_YES -> true
            NotificationHelper.ACTION_ANSWER_NO -> false
            else -> return
        }
        val app = context.applicationContext
        AnswerStore.get(app).add(Answer(timestamp = System.currentTimeMillis(), sober = sober))
        NotificationHelper.cancel(app)
        StatusNotifier.update(app)
        NotificationHelper.notifyDataChanged(app)
    }
}
