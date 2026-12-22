package com.claritymind.app.domain

import com.claritymind.app.data.CheckIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class StatsTest {
    private val zone = ZoneId.of("Asia/Barnaul")
    private val today = LocalDate.of(2026, 12, 20)

    private fun ts(date: LocalDate, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    private fun entry(
        date: LocalDate,
        hour: Int,
        yes: Boolean,
        minute: Int = 0,
        habitId: String = "sleep",
    ): CheckIn =
        CheckIn(
            id = "$habitId-$date-$hour-$minute-$yes",
            habitId = habitId,
            timestamp = ts(date, hour, minute),
            yes = yes,
        )

    @Test
    fun `empty history has no percentages`() {
        val stats = Stats.overall(emptyList(), today, zone)
        assertEquals(0, stats.total)
        assertNull(stats.yesPercent)
        assertNull(stats.last7Percent)
        assertEquals(0, stats.todayYes)
        assertEquals(0, stats.todayNo)
    }

    @Test
    fun `overall counts today, week and all answers`() {
        val entries = listOf(
            entry(today, 9, true),
            entry(today, 12, false),
            entry(today, 15, true),
            entry(today.minusDays(1), 20, true),
            entry(today.minusDays(6), 10, true),
            entry(today.minusDays(7), 10, false),
            entry(today.minusDays(8), 10, true),
        )

        val stats = Stats.overall(entries, today, zone)
        assertEquals(7, stats.total)
        assertEquals(5, stats.yes)
        assertEquals(2, stats.no)
        assertEquals(2, stats.todayYes)
        assertEquals(1, stats.todayNo)
        assertEquals(5, stats.last7Total)
        assertEquals(4, stats.last7Yes)
        assertEquals(80, stats.last7Percent)
        assertEquals(71, stats.yesPercent)
    }

    @Test
    fun `answers from another habit are only counted when passed in`() {
        val sleep = listOf(entry(today, 9, true), entry(today, 10, false))
        val walk = listOf(entry(today, 11, true, habitId = "walk"))

        val sleepStats = Stats.overall(sleep, today, zone)
        assertEquals(2, sleepStats.total)
        assertEquals(1, sleepStats.yes)
        assertEquals(1, sleepStats.no)

        val allStats = Stats.overall(sleep + walk, today, zone)
        assertEquals(3, allStats.total)
        assertEquals(2, allStats.yes)
        assertEquals(1, allStats.no)
    }

    @Test
    fun `daily counts cover the requested span oldest first`() {
        val entries = listOf(
            entry(today, 9, true),
            entry(today, 10, true),
            entry(today, 11, false),
            entry(today.minusDays(2), 9, false),
            entry(today.minusDays(13), 9, true),
            entry(today.minusDays(14), 9, true),
        )
        val days = Stats.dailyCounts(entries, today, 14, zone)
        assertEquals(14, days.size)
        assertEquals(today.minusDays(13), days.first().date)
        assertEquals(today, days.last().date)

        assertEquals(1, days.first().yes)
        assertEquals(0, days.first().no)
        assertEquals(0, days[11].yes)
        assertEquals(1, days[11].no)
        assertEquals(2, days.last().yes)
        assertEquals(1, days.last().no)
        assertEquals(3, days.last().total)
        // The entry from 14 days ago is outside the 14-day window.
        assertEquals(5, days.sumOf { it.total })
    }
}
