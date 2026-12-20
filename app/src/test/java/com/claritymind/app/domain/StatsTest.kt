package com.claritymind.app.domain

import com.claritymind.app.data.Answer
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

    private fun answer(date: LocalDate, hour: Int, sober: Boolean, minute: Int = 0): Answer =
        Answer(
            id = "$date-$hour-$minute-$sober",
            timestamp = ts(date, hour, minute),
            sober = sober,
        )

    @Test
    fun `empty history has no percentages and no streak`() {
        val stats = Stats.overall(emptyList(), today, zone)
        assertEquals(0, stats.total)
        assertNull(stats.soberPercent)
        assertNull(stats.last7Percent)
        assertEquals(0, stats.currentSoberStreak)
        assertEquals(0, stats.todaySober)
        assertEquals(0, stats.todayDrank)
    }

    @Test
    fun `overall counts today week and streak`() {
        val answers = listOf(
            answer(today, 9, true),
            answer(today, 12, false),
            answer(today, 15, true),
            answer(today.minusDays(1), 20, true),
            answer(today.minusDays(6), 10, true),
            answer(today.minusDays(7), 10, false),
            answer(today.minusDays(8), 10, true),
        ).sortedByDescending { it.timestamp }

        val stats = Stats.overall(answers, today, zone)
        assertEquals(7, stats.total)
        assertEquals(5, stats.sober)
        assertEquals(2, stats.drank)
        assertEquals(2, stats.todaySober)
        assertEquals(1, stats.todayDrank)
        assertEquals(5, stats.last7Total)
        assertEquals(4, stats.last7Sober)
        assertEquals(80, stats.last7Percent)
        assertEquals(1, stats.currentSoberStreak)
        assertEquals(71, stats.soberPercent)
    }

    @Test
    fun `streak is zero when the latest answer is not sober`() {
        val answers = listOf(answer(today, 12, true), answer(today, 13, false))
        assertEquals(0, Stats.overall(answers, today, zone).currentSoberStreak)
    }

    @Test
    fun `streak counts all consecutive sober answers`() {
        val answers = (0..4).map { answer(today.minusDays(it.toLong()), 10, true) }
        assertEquals(5, Stats.overall(answers, today, zone).currentSoberStreak)
    }

    @Test
    fun `daily counts cover the requested span oldest first`() {
        val answers = listOf(
            answer(today, 9, true),
            answer(today, 10, true),
            answer(today, 11, false),
            answer(today.minusDays(2), 9, false),
            answer(today.minusDays(13), 9, true),
            answer(today.minusDays(14), 9, true),
        )
        val days = Stats.dailyCounts(answers, today, 14, zone)
        assertEquals(14, days.size)
        assertEquals(today.minusDays(13), days.first().date)
        assertEquals(today, days.last().date)

        assertEquals(1, days.first().sober)
        assertEquals(0, days.first().drank)
        assertEquals(0, days[11].sober)
        assertEquals(1, days[11].drank)
        assertEquals(2, days.last().sober)
        assertEquals(1, days.last().drank)
        assertEquals(3, days.last().total)
        // The answer from 14 days ago is outside the 14-day window.
        assertEquals(5, days.sumOf { it.total })
    }
}
