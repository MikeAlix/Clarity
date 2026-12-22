package com.claritymind.app.util

import android.content.Context
import com.claritymind.app.R
import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun localeOf(context: Context): Locale =
    context.resources.configuration.locales[0]

private fun isRussian(context: Context): Boolean =
    localeOf(context).language.equals("ru", ignoreCase = true)

fun capitalizeFirst(text: String, locale: Locale): String =
    text.replaceFirstChar { char -> if (char.isLowerCase()) char.titlecase(locale) else char.toString() }

fun clockText(minuteOfDay: Int): String {
    val normalized = ((minuteOfDay % 1440) + 1440) % 1440
    return String.format(Locale.US, "%02d:%02d", normalized / 60, normalized % 60)
}

fun checkInsCount(context: Context, count: Int): String =
    context.resources.getQuantityString(R.plurals.check_ins_count, count, count)

fun habitsCount(context: Context, count: Int): String =
    context.resources.getQuantityString(R.plurals.habits_count, count, count)

private fun datePattern(context: Context, russian: String, english: String): DateTimeFormatter =
    DateTimeFormatter.ofPattern(if (isRussian(context)) russian else english, localeOf(context))

fun formatFullDate(context: Context, date: LocalDate): String =
    capitalizeFirst(
        date.format(datePattern(context, "EEEE, d MMMM", "EEEE, MMMM d")),
        localeOf(context),
    )

fun formatTime(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(timestamp).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))

fun dayHeaderText(context: Context, date: LocalDate, today: LocalDate): String = when (date) {
    today -> context.getString(R.string.day_today)
    today.minusDays(1) -> context.getString(R.string.day_yesterday)
    else -> {
        val pattern = if (date.year == today.year) {
            datePattern(context, "d MMMM, EEEE", "EEEE, MMM d")
        } else {
            datePattern(context, "d MMMM yyyy, EEEE", "EEEE, MMM d, yyyy")
        }
        capitalizeFirst(date.format(pattern), localeOf(context))
    }
}

fun relativeDateTime(
    context: Context,
    timestamp: Long,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val moment = Instant.ofEpochMilli(timestamp).atZone(zone)
    val date = moment.toLocalDate()
    val time = formatTime(timestamp, zone)
    return when (date) {
        today -> context.getString(R.string.date_relative_today, time)
        today.minusDays(1) -> context.getString(R.string.date_relative_yesterday, time)
        else -> {
            val pattern = if (date.year == today.year) {
                datePattern(context, "d MMMM", "MMM d")
            } else {
                datePattern(context, "d MMMM yyyy", "MMM d, yyyy")
            }
            context.getString(R.string.date_on_at, date.format(pattern), time)
        }
    }
}

/** Lower-case phrase like "today at 14:30" or "tomorrow at 08:00". */
fun nextTriggerText(
    context: Context,
    nextAt: Long?,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    if (nextAt == null) return context.getString(R.string.next_trigger_none)
    val moment = Instant.ofEpochMilli(nextAt).atZone(zone)
    if (!moment.isAfter(ZonedDateTime.now(zone))) return context.getString(R.string.next_trigger_soon)
    val time = formatTime(nextAt, zone)
    val date = moment.toLocalDate()
    return when {
        date == today -> context.getString(R.string.date_today_at, time)
        date == today.plusDays(1) -> context.getString(R.string.date_tomorrow_at, time)
        else -> {
            val pattern = if (date.year == today.year) {
                datePattern(context, "d MMMM", "MMM d")
            } else {
                datePattern(context, "d MMMM yyyy", "MMM d, yyyy")
            }
            context.getString(R.string.date_on_at, date.format(pattern), time)
        }
    }
}

fun windowDescription(context: Context, startMinute: Int, endMinute: Int): String {
    val start = clockText(startMinute)
    val end = clockText(endMinute)
    return when {
        startMinute == endMinute -> context.getString(R.string.window_around)
        startMinute < endMinute -> context.getString(R.string.window_range, start, end)
        else -> context.getString(R.string.window_overnight, start, end)
    }
}

fun backupDateText(
    context: Context,
    timestamp: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): String = Instant.ofEpochMilli(timestamp).atZone(zone).format(
    datePattern(context, "d MMMM yyyy, HH:mm", "MMM d, yyyy, HH:mm"),
)

fun intervalLabel(context: Context, minutes: Int): String {
    if (minutes < 60) return context.getString(R.string.interval_minutes, minutes)
    return when {
        minutes % 60 == 0 -> context.getString(R.string.interval_hours, minutes / 60)
        minutes == 90 -> context.getString(R.string.interval_hour_half)
        else -> context.getString(R.string.interval_minutes, minutes)
    }
}

fun scheduleSummary(context: Context, schedule: ReminderConfig): String {
    if (!schedule.enabled) return context.getString(R.string.schedule_disabled_summary)
    return when (schedule.mode) {
        ReminderMode.DAILY -> context.getString(
            R.string.schedule_daily_summary,
            clockText(schedule.dailyMinute),
        )

        ReminderMode.FIXED -> context.getString(
            R.string.schedule_interval_summary,
            intervalLabel(context, schedule.intervalMinutes),
            clockText(schedule.windowStartMinute),
            clockText(schedule.windowEndMinute),
        )

        ReminderMode.RANDOM -> context.getString(
            R.string.schedule_random_summary,
            intervalLabel(context, schedule.minIntervalMinutes),
            intervalLabel(context, schedule.maxIntervalMinutes),
            clockText(schedule.windowStartMinute),
            clockText(schedule.windowEndMinute),
        )
    }
}
