package com.claritymind.app.reminder

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.claritymind.app.MainActivity
import com.claritymind.app.R
import com.claritymind.app.data.SettingsStore
import com.claritymind.app.data.TrackerStore
import com.claritymind.app.domain.HabitRotation
import com.claritymind.app.domain.Stats
import com.claritymind.app.util.capitalizeFirst
import com.claritymind.app.util.localizedContext
import com.claritymind.app.util.nextTriggerText
import com.claritymind.app.util.relativeDateTime
import java.time.LocalDate
import java.time.ZoneId

/**
 * Silent ongoing notification with the next habit question, reminder time and today's summary.
 * It exists only while reminders are enabled, habits exist and the user keeps the toggle on.
 */
object StatusNotifier {
    private const val REQUEST_CODE = 4

    fun update(context: Context) {
        val app = context.applicationContext
        val ui = app.localizedContext()
        val settings = SettingsStore(app).read()
        val store = TrackerStore.get(app)
        val habits = store.habits()
        if (!settings.reminders.enabled || !settings.showStatusNotification || habits.isEmpty()) {
            cancel(app)
            return
        }
        if (!NotificationHelper.canPostNotifications(app)) {
            cancel(app)
            return
        }
        NotificationHelper.createChannel(ui)

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val prefs = app.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        val nextAt = prefs.getLong(SettingsStore.KEY_NEXT_TRIGGER, -1L).takeIf { it > 0L }
        val locale = ui.resources.configuration.locales[0]
        val timeText = nextAt?.let {
            capitalizeFirst(nextTriggerText(ui, it, today, zone), locale)
        } ?: ui.getString(R.string.status_no_reminder)
        val timeLine = if (nextAt != null) {
            ui.getString(R.string.status_reminder_time, timeText)
        } else {
            timeText
        }

        val lastPrompted = prefs.getString(SettingsStore.KEY_LAST_PROMPTED_HABIT, null)
        val nextHabit = HabitRotation.next(habits, lastPrompted)
        val nextLine = nextHabit?.let { ui.getString(R.string.status_next_question, it.question) }
            ?: ui.getString(R.string.status_title)

        val checkIns = store.checkIns()
        val stats = Stats.overall(checkIns, today, zone)
        val todayLine = if (stats.todayYes + stats.todayNo > 0) {
            ui.getString(R.string.status_today, stats.todayYes, stats.todayNo)
        } else {
            ui.getString(R.string.status_no_check_ins_today)
        }
        val last = checkIns.firstOrNull()
        val lastLine = last?.let { entry ->
            val habitName = habits.firstOrNull { it.id == entry.habitId }?.name
            if (habitName == null) {
                null
            } else {
                ui.getString(
                    R.string.status_last,
                    habitName,
                    relativeDateTime(ui, entry.timestamp, today, zone),
                    ui.getString(if (entry.yes) R.string.state_yes else R.string.state_no),
                )
            }
        }
        val bigText = listOfNotNull(nextLine, timeLine, todayLine, lastLine).joinToString("\n")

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
            .setContentTitle(ui.getString(R.string.status_title))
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
