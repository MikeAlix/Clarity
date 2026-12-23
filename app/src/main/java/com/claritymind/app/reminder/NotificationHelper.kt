package com.claritymind.app.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.claritymind.app.MainActivity
import com.claritymind.app.R
import com.claritymind.app.data.Habit
import com.claritymind.app.domain.ReminderMode
import com.claritymind.app.util.localizedContext

object NotificationHelper {
    const val CHANNEL_ID = "checkins"
    private const val LEGACY_QUESTION_NOTIFICATION_ID = 4101
    private const val LEGACY_STATUS_NOTIFICATION_ID = 4100
    private const val LEGACY_STATUS_CHANNEL_ID = "status"

    const val ACTION_ANSWER_YES = "com.claritymind.app.action.ANSWER_YES"
    const val ACTION_ANSWER_NO = "com.claritymind.app.action.ANSWER_NO"
    const val ACTION_DATA_CHANGED = "com.claritymind.app.action.DATA_CHANGED"
    const val EXTRA_HABIT_ID = "habit_id"

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val reminderChannel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_description)
            enableVibration(true)
            enableLights(true)
            lightColor = 0xFF0F766E.toInt()
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }
        manager.createNotificationChannel(reminderChannel)
        manager.deleteNotificationChannel(LEGACY_STATUS_CHANNEL_ID)
    }

    fun canPostNotifications(context: Context): Boolean =
        NotificationManagerCompat.from(context.applicationContext).areNotificationsEnabled()

    /**
     * Posts one habit question. The compact and expanded layouts contain real Yes / No buttons,
     * so the user does not need to expand the notification to see them.
     */
    fun showCheckIn(context: Context, habit: Habit): Boolean {
        val app = context.applicationContext
        val ui = app.localizedContext()
        if (!canPostNotifications(app)) return false
        createChannel(ui)

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val contentIntent = PendingIntent.getActivity(
            app,
            1,
            Intent(app, MainActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            flags,
        )
        val yesIntent = answerIntent(app, ACTION_ANSWER_YES, requestCode = 2, habitId = habit.id)
        val noIntent = answerIntent(app, ACTION_ANSWER_NO, requestCode = 3, habitId = habit.id)
        val yesLabel = ui.getString(R.string.state_yes)
        val noLabel = ui.getString(R.string.state_no)

        val compact = checkInViews(
            context = ui,
            layoutId = R.layout.notification_habit_compact,
            habit = habit,
            yesLabel = yesLabel,
            noLabel = noLabel,
            yesIntent = yesIntent,
            noIntent = noIntent,
            contentIntent = contentIntent,
        )
        val expanded = checkInViews(
            context = ui,
            layoutId = R.layout.notification_habit_expanded,
            habit = habit,
            yesLabel = yesLabel,
            noLabel = noLabel,
            yesIntent = yesIntent,
            noIntent = noIntent,
            contentIntent = contentIntent,
        )

        val config = habit.schedule
        // An unanswered question should not hang in the tray longer than one full cycle.
        val timeoutMinutes = when (config.mode) {
            ReminderMode.DAILY -> 24 * 60
            ReminderMode.FIXED -> config.intervalMinutes
            ReminderMode.RANDOM -> config.maxIntervalMinutes
        }.coerceAtLeast(1)

        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clarity)
            .setColor(0xFF0F766E.toInt())
            .setContentTitle(habit.name)
            .setContentText(habit.question)
            .setStyle(NotificationCompat.BigTextStyle().bigText(habit.question))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setTimeoutAfter(timeoutMinutes * 60_000L)
            .setContentIntent(contentIntent)
            .setCustomContentView(compact)
            .setCustomBigContentView(expanded)
            .setCustomHeadsUpContentView(compact)
            .build()

        return try {
            NotificationManagerCompat.from(app).notify(notificationId(habit.id), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancel(context: Context, habitId: String) {
        NotificationManagerCompat.from(context.applicationContext).cancel(notificationId(habitId))
    }

    /** Clears a single question notification left by Clarity 2.1 or older. */
    fun cancelLegacy(context: Context) {
        NotificationManagerCompat.from(context.applicationContext).apply {
            cancel(LEGACY_QUESTION_NOTIFICATION_ID)
            cancel(LEGACY_STATUS_NOTIFICATION_ID)
        }
    }

    /** Tells a visible UI that habits, check-ins or the schedule have changed. */
    fun notifyDataChanged(context: Context) {
        val app = context.applicationContext
        app.sendBroadcast(Intent(ACTION_DATA_CHANGED).setPackage(app.packageName))
    }

    private fun checkInViews(
        context: Context,
        layoutId: Int,
        habit: Habit,
        yesLabel: String,
        noLabel: String,
        yesIntent: PendingIntent,
        noIntent: PendingIntent,
        contentIntent: PendingIntent,
    ): RemoteViews = RemoteViews(context.packageName, layoutId).apply {
        setTextViewText(R.id.notification_habit_name, habit.name)
        setTextViewText(R.id.notification_question, habit.question)
        setTextViewText(R.id.notification_yes, yesLabel)
        setTextViewText(R.id.notification_no, noLabel)
        setOnClickPendingIntent(R.id.notification_yes, yesIntent)
        setOnClickPendingIntent(R.id.notification_no, noIntent)
        setOnClickPendingIntent(R.id.notification_root, contentIntent)
    }

    private fun answerIntent(
        context: Context,
        action: String,
        requestCode: Int,
        habitId: String,
    ): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, AnswerReceiver::class.java)
                .setAction(action)
                .setData(Uri.parse("clarity://answer/$habitId/$requestCode"))
                .putExtra(EXTRA_HABIT_ID, habitId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun notificationId(habitId: String): Int =
        1_000_000 + (habitId.hashCode() and 0x3fffffff)
}
