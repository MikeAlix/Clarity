package com.claritymind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

class ReminderMathTest {
    private val zone = ZoneId.of("Asia/Barnaul")
    private val day = LocalDate.of(2026, 12, 20)
    private val start = 8 * 60
    private val end = 23 * 60

    private fun at(hour: Int, minute: Int, date: LocalDate = day): Long =
        LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `delay inside the window is added as is`() {
        assertEquals(at(11, 0), ReminderMath.nextTrigger(at(10, 0), 60, start, end, zone))
    }

    @Test
    fun `candidate before the window waits for opening`() {
        assertEquals(at(8, 0), ReminderMath.nextTrigger(at(6, 30), 60, start, end, zone))
    }

    @Test
    fun `candidate after the window waits for tomorrow`() {
        assertEquals(
            at(8, 0, day.plusDays(1)),
            ReminderMath.nextTrigger(at(22, 30), 60, start, end, zone),
        )
    }

    @Test
    fun `candidate exactly at closing moves to tomorrow`() {
        assertEquals(
            at(8, 0, day.plusDays(1)),
            ReminderMath.nextTrigger(at(22, 0), 60, start, end, zone),
        )
    }

    @Test
    fun `candidate exactly at opening is accepted`() {
        assertEquals(at(8, 0), ReminderMath.nextTrigger(at(7, 0), 60, start, end, zone))
    }

    @Test
    fun `equal start and end means around the clock`() {
        assertEquals(at(23, 30), ReminderMath.nextTrigger(at(22, 30), 60, 600, 600, zone))
    }

    @Test
    fun `overnight window keeps a pre midnight candidate`() {
        assertEquals(at(23, 0), ReminderMath.nextTrigger(at(22, 0), 60, 22 * 60, 6 * 60, zone))
    }

    @Test
    fun `overnight window moves a morning candidate to the evening`() {
        assertEquals(at(22, 0), ReminderMath.nextTrigger(at(6, 0), 60, 22 * 60, 6 * 60, zone))
    }

    @Test
    fun `overnight window accepts an early morning candidate`() {
        assertEquals(at(2, 0), ReminderMath.nextTrigger(at(1, 0), 60, 22 * 60, 6 * 60, zone))
    }

    @Test
    fun `window membership wraps past midnight`() {
        assertTrue(ReminderMath.inWindow(23 * 60, 22 * 60, 6 * 60))
        assertTrue(ReminderMath.inWindow(5 * 60 + 59, 22 * 60, 6 * 60))
        assertFalse(ReminderMath.inWindow(6 * 60, 22 * 60, 6 * 60))
        assertFalse(ReminderMath.inWindow(12 * 60, 22 * 60, 6 * 60))
        assertTrue(ReminderMath.inWindow(8 * 60, 8 * 60, 23 * 60))
        assertFalse(ReminderMath.inWindow(23 * 60, 8 * 60, 23 * 60))
    }

    @Test
    fun `rescheduling keeps the rhythm anchored to the planned time`() {
        assertEquals(
            at(11, 0),
            ReminderMath.nextAfterFire(at(10, 0), at(10, 3), 60, start, end, zone),
        )
    }

    @Test
    fun `a long delayed alarm counts from now`() {
        assertEquals(
            at(13, 30),
            ReminderMath.nextAfterFire(at(10, 0), at(12, 30), 60, start, end, zone),
        )
    }

    @Test
    fun `closing window and delayed fire moves to the next opening`() {
        assertEquals(
            at(8, 0, day.plusDays(1)),
            ReminderMath.nextAfterFire(at(22, 0), at(23, 30), 60, start, end, zone),
        )
    }

    @Test
    fun `fixed mode uses the configured interval`() {
        val config = ReminderConfig(mode = ReminderMode.FIXED, intervalMinutes = 45)
        assertEquals(45, ReminderMath.drawDelayMinutes(config, Random(1)))
    }

    @Test
    fun `random mode stays inside the range and actually varies`() {
        val config = ReminderConfig(
            mode = ReminderMode.RANDOM,
            minIntervalMinutes = 30,
            maxIntervalMinutes = 120,
        )
        val random = Random(42)
        val draws = List(500) { ReminderMath.drawDelayMinutes(config, random) }
        assertTrue(draws.all { it in 30..120 })
        assertTrue(draws.toSet().size > 30)
        assertTrue(draws.any { it < 50 })
        assertTrue(draws.any { it > 100 })
    }

    @Test
    fun `random mode with one allowed value always returns it`() {
        val config = ReminderConfig(
            mode = ReminderMode.RANDOM,
            minIntervalMinutes = 60,
            maxIntervalMinutes = 60,
        )
        assertEquals(60, ReminderMath.drawDelayMinutes(config, Random(1)))
    }

    @Test
    fun `daily reminder later today is scheduled for today`() {
        assertEquals(
            at(9, 0),
            ReminderMath.nextDailyTrigger(at(7, 0), dailyMinute = 9 * 60, zone = zone),
        )
    }

    @Test
    fun `daily reminder exactly now moves to tomorrow`() {
        assertEquals(
            at(9, 0, day.plusDays(1)),
            ReminderMath.nextDailyTrigger(at(9, 0), dailyMinute = 9 * 60, zone = zone),
        )
    }

    @Test
    fun `daily reminder after its time moves to tomorrow`() {
        assertEquals(
            at(9, 0, day.plusDays(1)),
            ReminderMath.nextDailyTrigger(at(10, 0), dailyMinute = 9 * 60, zone = zone),
        )
    }

    @Test
    fun `daily schedule ignores interval windows and wraps to the next day`() {
        val config = ReminderConfig(
            enabled = true,
            mode = ReminderMode.DAILY,
            windowStartMinute = 10 * 60,
            windowEndMinute = 12 * 60,
            dailyMinute = 9 * 60,
        )
        assertEquals(24 * 60, ReminderMath.drawDelayMinutes(config, Random(1)))
        assertEquals(
            at(9, 0, day.plusDays(1)),
            ReminderMath.nextDailyTrigger(
                nowMillis = at(9, 0),
                dailyMinute = config.dailyMinute,
                zone = zone,
            ),
        )
    }
}
