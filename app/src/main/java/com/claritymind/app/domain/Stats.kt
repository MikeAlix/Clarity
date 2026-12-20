package com.claritymind.app.domain

import com.claritymind.app.data.Answer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class DayCount(
    val date: LocalDate,
    val sober: Int,
    val drank: Int,
) {
    val total: Int get() = sober + drank
}

data class OverallStats(
    val total: Int,
    val sober: Int,
    val drank: Int,
    val todaySober: Int,
    val todayDrank: Int,
    val last7Total: Int,
    val last7Sober: Int,
    val currentSoberStreak: Int,
) {
    val soberPercent: Int? get() = percent(sober, total)
    val last7Percent: Int? get() = percent(last7Sober, last7Total)

    private fun percent(part: Int, whole: Int): Int? =
        if (whole == 0) null else (part * 100.0 / whole).roundToInt()
}

object Stats {
    fun localDate(timestamp: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

    fun overall(answers: List<Answer>, today: LocalDate, zone: ZoneId): OverallStats {
        val dated = answers.map { it to localDate(it.timestamp, zone) }
        val weekStart = today.minusDays(6)
        val week = dated.filter { (_, date) -> !date.isBefore(weekStart) && !date.isAfter(today) }

        var streak = 0
        for (answer in answers.sortedByDescending { it.timestamp }) {
            if (!answer.sober) break
            streak++
        }

        return OverallStats(
            total = answers.size,
            sober = answers.count { it.sober },
            drank = answers.count { !it.sober },
            todaySober = dated.count { (answer, date) -> date == today && answer.sober },
            todayDrank = dated.count { (answer, date) -> date == today && !answer.sober },
            last7Total = week.size,
            last7Sober = week.count { (answer, _) -> answer.sober },
            currentSoberStreak = streak,
        )
    }

    /** Days are returned oldest first, always exactly [days] entries (including empty days). */
    fun dailyCounts(
        answers: List<Answer>,
        today: LocalDate,
        days: Int,
        zone: ZoneId,
    ): List<DayCount> {
        require(days >= 1) { "days must be positive" }
        val first = today.minusDays((days - 1).toLong())
        val sober = IntArray(days)
        val drank = IntArray(days)
        answers.forEach { answer ->
            val date = localDate(answer.timestamp, zone)
            val index = java.time.temporal.ChronoUnit.DAYS.between(first, date).toInt()
            if (index in 0 until days) {
                if (answer.sober) sober[index]++ else drank[index]++
            }
        }
        return List(days) { index ->
            DayCount(date = first.plusDays(index.toLong()), sober = sober[index], drank = drank[index])
        }
    }
}
