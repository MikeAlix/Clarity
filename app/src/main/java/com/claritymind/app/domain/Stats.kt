package com.claritymind.app.domain

import com.claritymind.app.data.CheckIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class DayCount(
    val date: LocalDate,
    val yes: Int,
    val no: Int,
) {
    val total: Int get() = yes + no
}

data class HabitStats(
    val total: Int,
    val yes: Int,
    val no: Int,
    val todayYes: Int,
    val todayNo: Int,
    val last7Total: Int,
    val last7Yes: Int,
) {
    val yesPercent: Int? get() = percent(yes, total)
    val last7Percent: Int? get() = percent(last7Yes, last7Total)

    private fun percent(part: Int, whole: Int): Int? =
        if (whole == 0) null else (part * 100.0 / whole).roundToInt()
}

object Stats {
    fun localDate(timestamp: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

    fun overall(checkIns: List<CheckIn>, today: LocalDate, zone: ZoneId): HabitStats {
        val dated = checkIns.map { it to localDate(it.timestamp, zone) }
        val weekStart = today.minusDays(6)
        val week = dated.filter { (_, date) -> !date.isBefore(weekStart) && !date.isAfter(today) }

        return HabitStats(
            total = checkIns.size,
            yes = checkIns.count { it.yes },
            no = checkIns.count { !it.yes },
            todayYes = dated.count { (entry, date) -> date == today && entry.yes },
            todayNo = dated.count { (entry, date) -> date == today && !entry.yes },
            last7Total = week.size,
            last7Yes = week.count { (entry, _) -> entry.yes },
        )
    }

    /** Days are returned oldest first, always exactly [days] entries (including empty days). */
    fun dailyCounts(
        checkIns: List<CheckIn>,
        today: LocalDate,
        days: Int,
        zone: ZoneId,
    ): List<DayCount> {
        require(days >= 1) { "days must be positive" }
        val first = today.minusDays((days - 1).toLong())
        val yes = IntArray(days)
        val no = IntArray(days)
        checkIns.forEach { entry ->
            val date = localDate(entry.timestamp, zone)
            val index = java.time.temporal.ChronoUnit.DAYS.between(first, date).toInt()
            if (index in 0 until days) {
                if (entry.yes) yes[index]++ else no[index]++
            }
        }
        return List(days) { index ->
            DayCount(date = first.plusDays(index.toLong()), yes = yes[index], no = no[index])
        }
    }
}
