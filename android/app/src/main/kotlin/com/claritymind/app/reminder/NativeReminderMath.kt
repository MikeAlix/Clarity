package com.claritymind.app.reminder

import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random

object NativeReminderMath {
    private val fixedIntervals = setOf(15, 30, 60, 120, 180)
    private val randomMins = setOf(15, 30, 45, 60, 90, 120, 180)
    private val randomMaxs = setOf(30, 45, 60, 90, 120, 180, 240)

    fun inWindow(minuteOfDay: Int, startMinute: Int, endMinute: Int): Boolean {
        val minute = ((minuteOfDay % 1440) + 1440) % 1440
        if (startMinute == endMinute) return true
        return if (startMinute < endMinute) {
            minute >= startMinute && minute < endMinute
        } else {
            minute >= startMinute || minute < endMinute
        }
    }

    fun nextTrigger(nowMillis: Long, delayMinutes: Int, startMinute: Int, endMinute: Int): Long {
        require(delayMinutes >= 1)
        val zone = ZoneId.systemDefault()
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val candidate = now.plusMinutes(delayMinutes.toLong())
        if (startMinute == endMinute || inWindow(candidate.hour * 60 + candidate.minute, startMinute, endMinute)) {
            return candidate.toInstant().toEpochMilli()
        }
        var windowStart = candidate.toLocalDate().atTime(startMinute / 60, startMinute % 60).atZone(zone)
        if (!windowStart.isAfter(candidate)) {
            windowStart = candidate.toLocalDate().plusDays(1).atTime(startMinute / 60, startMinute % 60).atZone(zone)
        }
        return windowStart.toInstant().toEpochMilli()
    }

    fun nextDailyTrigger(nowMillis: Long, dailyMinute: Int): Long {
        val zone = ZoneId.systemDefault()
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val normalized = ((dailyMinute % 1440) + 1440) % 1440
        var candidate = now.toLocalDate().atTime(normalized / 60, normalized % 60).atZone(zone)
        if (!candidate.isAfter(now)) {
            candidate = now.toLocalDate().plusDays(1).atTime(normalized / 60, normalized % 60).atZone(zone)
        }
        return candidate.toInstant().toEpochMilli()
    }

    fun nextAfterFire(scheduledAtMillis: Long, nowMillis: Long, delayMinutes: Int, startMinute: Int, endMinute: Int): Long {
        val candidate = nextTrigger(scheduledAtMillis, delayMinutes, startMinute, endMinute)
        return if (candidate > nowMillis) candidate else nextTrigger(nowMillis, delayMinutes, startMinute, endMinute)
    }

    fun drawDelayMinutes(schedule: NativeSchedule, random: Random = Random.Default): Int {
        return when (schedule.mode.uppercase()) {
            "DAILY" -> 24 * 60
            "FIXED" -> if (schedule.intervalMinutes in fixedIntervals) schedule.intervalMinutes else 60
            else -> {
                val low = if (schedule.randomMinMinutes in randomMins) schedule.randomMinMinutes else 30
                val high = if (schedule.randomMaxMinutes in randomMaxs && schedule.randomMaxMinutes > low) {
                    schedule.randomMaxMinutes
                } else {
                    maxOf(low + 15, 120).coerceAtMost(240)
                }
                if (high <= low) low else random.nextInt(low, high + 1)
            }
        }
    }

    fun nextTime(schedule: NativeSchedule, nowMillis: Long, afterFireAt: Long? = null): Long {
        return when (schedule.mode.uppercase()) {
            "DAILY" -> nextDailyTrigger(afterFireAt ?: nowMillis, schedule.dailyMinute)
            else -> {
                val delay = drawDelayMinutes(schedule)
                if (afterFireAt == null) {
                    nextTrigger(nowMillis, delay, schedule.windowStartMinute, schedule.windowEndMinute)
                } else {
                    nextAfterFire(afterFireAt, nowMillis, delay, schedule.windowStartMinute, schedule.windowEndMinute)
                }
            }
        }
    }
}
