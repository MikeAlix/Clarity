package com.claritymind.app.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.claritymind.app.MainActivity
import com.claritymind.app.R
import com.claritymind.app.data.SettingsStore
import com.claritymind.app.domain.ReminderMode

object NotificationHelper {
    const val CHANNEL_ID = "checkins"
    const val NOTIFICATION_ID = 4101
    const val STATUS_CHANNEL_ID = "status"
    const val STATUS_NOTIFICATION_ID = 4100

    const val ACTION_ANSWER_YES = "com.claritymind.app.action.ANSWER_YES"
    const val ACTION_ANSWER_NO = "com.claritymind.app.action.ANSWER_NO"
    const val ACTION_DATA_CHANGED = "com.claritymind.app.action.DATA_CHANGED"

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.channel_description)
                enableVibration(true)
                enableLights(true)
                lightColor = 0xFF0F766E.toInt()
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
            }
            manager.createNotificationChannel(channel)
        }

        if (manager.getNotificationChannel(STATUS_CHANNEL_ID) == null) {
            val statusChannel = NotificationChannel(
                STATUS_CHANNEL_ID,
                context.getString(R.string.status_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.status_channel_description)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(statusChannel)
        }
    }

    fun canPostNotifications(context: Context): Boolean =
        NotificationManagerCompat.from(context.applicationContext).areNotificationsEnabled()

    /** Posts the question "Ты трезв сейчас?" with two answer actions. Returns false if it could not. */
    fun showCheckIn(context: Context): Boolean {
        val app = context.applicationContext
        if (!canPostNotifications(app)) return false
        createChannel(app)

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
        val yesIntent = answerIntent(app, ACTION_ANSWER_YES, requestCode = 2)
        val noIntent = answerIntent(app, ACTION_ANSWER_NO, requestCode = 3)

        val config = SettingsStore(app).read().reminders
        // An unanswered question should not hang in the tray longer than one full cycle.
        val timeoutMinutes = when (config.mode) {
            ReminderMode.FIXED -> config.intervalMinutes
            ReminderMode.RANDOM -> config.maxIntervalMinutes
        }.coerceAtLeast(1)

        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clarity)
            .setColor(0xFF0F766E.toInt())
            .setContentTitle(app.getString(R.string.notification_title))
            .setContentText(app.getString(R.string.notification_text))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(app.getString(R.string.notification_big_text)),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setTimeoutAfter(timeoutMinutes * 60_000L)
            .setContentIntent(contentIntent)
            .addAction(0, app.getString(R.string.action_yes), yesIntent)
            .addAction(0, app.getString(R.string.action_no), noIntent)
            .build()

        return try {
            NotificationManagerCompat.from(app).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context.applicationContext).cancel(NOTIFICATION_ID)
    }

    /** Tells a visible UI that answers or the schedule have changed. */
    fun notifyDataChanged(context: Context) {
        val app = context.applicationContext
        app.sendBroadcast(Intent(ACTION_DATA_CHANGED).setPackage(app.packageName))
    }

    private fun answerIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, AnswerReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
