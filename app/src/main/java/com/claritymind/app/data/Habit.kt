package com.claritymind.app.data

import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMode
import java.util.UUID

object HabitLimits {
    const val MAX_HABITS = 100
    const val MAX_NAME_LENGTH = 60
    const val MAX_QUESTION_LENGTH = 200
    const val MAX_ID_LENGTH = 128
}

data class Habit(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val question: String,
    val createdAt: Long = System.currentTimeMillis(),
    val schedule: ReminderConfig = ReminderConfig(
        mode = ReminderMode.DAILY,
        dailyMinute = 9 * 60,
    ),
)
