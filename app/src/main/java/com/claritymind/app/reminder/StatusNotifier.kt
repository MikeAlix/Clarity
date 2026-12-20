package com.claritymind.app.reminder

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.claritymind.app.MainActivity
import com.claritymind.app.R
import com.claritymind.app.data.AnswerStore
import com.claritymind.app.data.SettingsStore
import com.claritymind.app.domain.Stats
import com.claritymind.app.util.nextTriggerText
import com.claritymind.app.util.relativeDateTime
import java.time.LocalDate
import java.time.ZoneId

/**
 * Persistent silent notification with the app's current activity: the next question,
 * today's answers and the last answer. It exists only while reminders are enabled,
 * notifications are allowed and the user has not switched it off in Settings.
 */
object StatusNotifier {
    private const val REQUEST_CODE = 4

    fun update(context: Context) {
        val app = context.applicationContext
        val settings = SettingsStore(app).read()
        if (!settings.reminders.enabled || !settings.showStatusNotification) {
            cancel(app)
            return
        }
        if (!NotificationHelper.canPostNotifications(app)) {
            cancel(app)
            return
        }
        NotificationHelper.createChannel(app)

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val prefs = app.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        val nextAt = prefs.getLong(SettingsStore.KEY_NEXT_TRIGGER, -1L).takeIf { it > 0L }
        val nextText = nextAt?.let { nextTriggerText(it, today, zone) } ?: "скоро"

        val answers = AnswerStore.get(app).all()
        val stats = Stats.overall(answers, today, zone)
        val nextLine = app.getString(R.string.status_next, nextText)
        val todayLine = if (stats.todaySober + stats.todayDrank > 0) {
            app.getString(R.string.status_today, stats.todaySober, stats.todayDrank)
        } else {
            app.getString(R.string.status_no_answers_today)
        }
        val last = answers.firstOrNull()
        val lastLine = last?.let { answer ->
            app.getString(
                R.string.status_last,
                relativeDateTime(answer.timestamp, today, zone).replaceFirstChar { it.lowercase() },
                app.getString(if (answer.sober) R.string.answer_sober else R.string.answer_drank),
            )
        }
        val bigText = listOfNotNull(nextLine, todayLine, lastLine).joinToString("\n")

        val contentIntent = PendingIntent.getActivity(
            app,
            REQUEST_CODE,
            Intent(app, MainActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(app, NotificationHelper.STATUS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clarity)
            .setColor(0xFF0F766E.toInt())
            .setContentTitle(app.getString(R.string.status_title))
            .setContentText(nextLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(app)
                .notify(NotificationHelper.STATUS_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the call.
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context.applicationContext)
            .cancel(NotificationHelper.STATUS_NOTIFICATION_ID)
    }
}
