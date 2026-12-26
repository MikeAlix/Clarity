package com.claritymind.app.reminder

import android.app.Notification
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
import java.util.Locale

object NotificationHelper {
    const val CHANNEL_ID = "checkins"
    private const val LEGACY_QUESTION_NOTIFICATION_ID = 4101
    private const val LEGACY_STATUS_NOTIFICATION_ID = 4100
    private const val LEGACY_STATUS_CHANNEL_ID = "status"

    const val ACTION_ANSWER_YES = "com.claritymind.app.action.ANSWER_YES"
    const val ACTION_ANSWER_NO = "com.claritymind.app.action.ANSWER_NO"
    const val ACTION_DATA_CHANGED = "com.claritymind.app.action.DATA_CHANGED"
    const val EXTRA_HABIT_ID = "habit_id"

    private const val EXTRA_SCHEDULED_AT = "scheduled_at"

    fun resolveLanguage(languageTag: String?): String {
        val language = if (languageTag.isNullOrBlank() || languageTag == "system") {
            Locale.getDefault().language
        } else {
            languageTag
        }
        return if (language.startsWith("ru")) "ru" else "en"
    }

    private fun text(language: String, en: String, ru: String): String = if (language == "ru") ru else en

    fun createChannel(context: Context, languageTag: String? = null) {
        val app = context.applicationContext
        val language = resolveLanguage(languageTag)
        val manager = app.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            text(language, "Habit questions", "Вопросы о привычках"),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = text(
                language,
                "Yes and No questions for your habits",
                "Вопросы «Да / Нет» по вашим привычкам",
            )
            enableVibration(true)
            enableLights(true)
            lightColor = 0xFF0F766E.toInt()
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
        manager.deleteNotificationChannel(LEGACY_STATUS_CHANNEL_ID)
    }

    fun showCheckIn(context: Context, habit: NativeHabit, languageTag: String?): Boolean {
        val app = context.applicationContext
        val manager = NotificationManagerCompat.from(app)
        if (!manager.areNotificationsEnabled()) return false
        val language = resolveLanguage(languageTag)
        createChannel(app, languageTag)
        val yesLabel = text(language, "Yes", "Да")
        val noLabel = text(language, "No", "Нет")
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
        val yesIntent = answerIntent(app, ACTION_ANSWER_YES, 2, habit.id)
        val noIntent = answerIntent(app, ACTION_ANSWER_NO, 3, habit.id)
        val compact = checkInViews(
            app,
            R.layout.notification_habit_compact,
            habit,
            yesLabel,
            noLabel,
            yesIntent,
            noIntent,
            contentIntent,
        )
        val expanded = checkInViews(
            app,
            R.layout.notification_habit_expanded,
            habit,
            yesLabel,
            noLabel,
            yesIntent,
            noIntent,
            contentIntent,
        )
        val timeoutMinutes = when (habit.schedule.mode.uppercase()) {
            "DAILY" -> 24 * 60
            "FIXED" -> habit.schedule.intervalMinutes
            else -> habit.schedule.randomMaxMinutes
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
            manager.notify(notificationId(habit.id), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancel(context: Context, habitId: String) {
        NotificationManagerCompat.from(context.applicationContext).cancel(notificationId(habitId))
    }

    fun cancelLegacy(context: Context) {
        NotificationManagerCompat.from(context.applicationContext).apply {
            cancel(LEGACY_QUESTION_NOTIFICATION_ID)
            cancel(LEGACY_STATUS_NOTIFICATION_ID)
        }
    }

    fun notifyDataChanged(context: Context) {
        val app = context.applicationContext
        app.sendBroadcast(Intent(ACTION_DATA_CHANGED).setPackage(app.packageName))
    }

    private fun checkInViews(
        context: Context,
        layoutId: Int,
        habit: NativeHabit,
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

    private fun answerIntent(context: Context, action: String, requestCode: Int, habitId: String): PendingIntent =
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
