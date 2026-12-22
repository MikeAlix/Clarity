package com.claritymind.app.domain

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

enum class ReminderMode { DAILY, FIXED, RANDOM }

data class ReminderConfig(
    val enabled: Boolean = true,
    val mode: ReminderMode = ReminderMode.FIXED,
    val intervalMinutes: Int = 60,
    val minIntervalMinutes: Int = 30,
    val maxIntervalMinutes: Int = 120,
    val windowStartMinute: Int = 8 * 60,
    val windowEndMinute: Int = 23 * 60,
    val dailyMinute: Int = 9 * 60,
)

/**
 * Pure scheduling math. No Android dependencies, so it can be unit-tested on the JVM.
 *
 * A window is [start, end). If start == end the window is open around the clock.
 * If start > end the window wraps past midnight (for example 22:00 - 06:00).
 */
object ReminderMath {
    const val MIN_INTERVAL_MINUTES = 15
    private const val MINUTES_PER_DAY = 24 * 60

    fun inWindow(minuteOfDay: Int, startMinute: Int, endMinute: Int): Boolean {
        val minute = ((minuteOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        if (startMinute == endMinute) return true
        return if (startMinute < endMinute) {
            minute >= startMinute && minute < endMinute
        } else {
            minute >= startMinute || minute < endMinute
        }
    }

    fun inWindow(time: ZonedDateTime, startMinute: Int, endMinute: Int): Boolean =
        inWindow(time.hour * 60 + time.minute, startMinute, endMinute)

    /** The next moment that is at least [delayMinutes] after [nowMillis] and lies inside the window. */
    fun nextTrigger(
        nowMillis: Long,
        delayMinutes: Int,
        startMinute: Int,
        endMinute: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        require(delayMinutes >= 1) { "delayMinutes must be positive" }
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val candidate = now.plusMinutes(delayMinutes.toLong())
        if (startMinute == endMinute || inWindow(candidate, startMinute, endMinute)) {
            return candidate.toInstant().toEpochMilli()
        }
        val startTime = LocalTime.of(startMinute / 60, startMinute % 60)
        val date = candidate.toLocalDate()
        var windowStart = ZonedDateTime.of(date, startTime, zone)
        if (!windowStart.isAfter(candidate)) {
            windowStart = ZonedDateTime.of(date.plusDays(1), startTime, zone)
        }
        return windowStart.toInstant().toEpochMilli()
    }

    /** Next occurrence of a daily reminder strictly after [nowMillis]. */
    fun nextDailyTrigger(
        nowMillis: Long,
        dailyMinute: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val normalized = ((dailyMinute % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val time = LocalTime.of(normalized / 60, normalized % 60)
        var candidate = ZonedDateTime.of(now.toLocalDate(), time, zone)
        if (!candidate.isAfter(now)) candidate = candidate.plusDays(1)
        return candidate.toInstant().toEpochMilli()
    }

    /**
     * Reschedules relative to the moment the previous alarm was supposed to fire, so the rhythm
     * does not drift. If the alarm was delayed by more than the new interval, counts from now.
     */
    fun nextAfterFire(
        scheduledAtMillis: Long,
        nowMillis: Long,
        nextDelayMinutes: Int,
        startMinute: Int,
        endMinute: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val candidate = nextTrigger(scheduledAtMillis, nextDelayMinutes, startMinute, endMinute, zone)
        return if (candidate > nowMillis) {
            candidate
        } else {
            nextTrigger(nowMillis, nextDelayMinutes, startMinute, endMinute, zone)
        }
    }

    /** Draws the delay for the next reminder: fixed interval or a random value in [min, max]. */
    fun drawDelayMinutes(config: ReminderConfig, random: Random): Int =
        when (config.mode) {
            ReminderMode.DAILY -> 24 * 60
            ReminderMode.FIXED -> config.intervalMinutes.coerceAtLeast(MIN_INTERVAL_MINUTES)
            ReminderMode.RANDOM -> {
                val low = config.minIntervalMinutes.coerceAtLeast(MIN_INTERVAL_MINUTES)
                val high = config.maxIntervalMinutes.coerceAtLeast(low)
                if (high == low) low else random.nextInt(low, high + 1)
            }
        }
}
