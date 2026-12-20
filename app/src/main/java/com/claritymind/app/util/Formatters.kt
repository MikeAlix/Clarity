package com.claritymind.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RU = Locale.forLanguageTag("ru")

private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", RU)
private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMMM", RU)
private val DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("d MMMM yyyy", RU)
private val FULL_DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM", RU)
private val DAY_HEADER = DateTimeFormatter.ofPattern("d MMMM, EEEE", RU)
private val DAY_HEADER_YEAR = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", RU)
private val BACKUP_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", RU)

fun capitalizeFirst(text: String): String =
    text.replaceFirstChar { char -> if (char.isLowerCase()) char.titlecase(RU) else char.toString() }

fun clockText(minuteOfDay: Int): String {
    val normalized = ((minuteOfDay % 1440) + 1440) % 1440
    return String.format(Locale.US, "%02d:%02d", normalized / 60, normalized % 60)
}

fun plural(count: Int, one: String, few: String, many: String): String {
    val mod10 = count % 10
    val mod100 = count % 100
    val word = when {
        mod10 == 1 && mod100 != 11 -> one
        mod10 in 2..4 && mod100 !in 12..14 -> few
        else -> many
    }
    return "$count $word"
}

fun answersCount(count: Int): String = plural(count, "ответ", "ответа", "ответов")

/** Genitive form for "N из M ...": "1 из 1 ответа", "2 из 5 ответов". */
fun answersGenitive(count: Int): String =
    if (count % 10 == 1 && count % 100 != 11) "ответа" else "ответов"

fun formatFullDate(date: LocalDate): String = capitalizeFirst(date.format(FULL_DATE))

fun formatTime(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(timestamp).atZone(zone).format(TIME_FORMAT)

fun dayHeaderText(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Сегодня"
    today.minusDays(1) -> "Вчера"
    else -> if (date.year == today.year) date.format(DAY_HEADER) else date.format(DAY_HEADER_YEAR)
}

fun relativeDateTime(timestamp: Long, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): String {
    val moment = Instant.ofEpochMilli(timestamp).atZone(zone)
    val date = moment.toLocalDate()
    val time = moment.format(TIME_FORMAT)
    return when (date) {
        today -> "Сегодня, $time"
        today.minusDays(1) -> "Вчера, $time"
        else -> if (date.year == today.year) {
            "${date.format(DAY_MONTH)}, $time"
        } else {
            "${date.format(DAY_MONTH_YEAR)}, $time"
        }
    }
}

fun backupDateText(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(timestamp).atZone(zone).format(BACKUP_DATE)

/** Lower-case phrase like "сегодня в 14:30" or "завтра в 08:00". */
fun nextTriggerText(
    nextAt: Long?,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    if (nextAt == null) return "пока не запланирован"
    val moment = Instant.ofEpochMilli(nextAt).atZone(zone)
    if (!moment.isAfter(ZonedDateTime.now(zone))) return "вот-вот"
    val time = moment.format(TIME_FORMAT)
    val date = moment.toLocalDate()
    return when {
        date == today -> "сегодня в $time"
        date == today.plusDays(1) -> "завтра в $time"
        date.year == today.year -> "${date.format(DAY_MONTH)} в $time"
        else -> "${date.format(DAY_MONTH_YEAR)} в $time"
    }
}

fun windowDescription(startMinute: Int, endMinute: Int): String = when {
    startMinute == endMinute -> "Окно одинаковое — напоминания приходят круглосуточно."
    startMinute < endMinute -> "Активно с ${clockText(startMinute)} до ${clockText(endMinute)}."
    else -> "Активно с ${clockText(startMinute)} до ${clockText(endMinute)} — окно переходит через полночь."
}
