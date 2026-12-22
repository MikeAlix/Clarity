package com.claritymind.app.domain

/** Choices offered in the UI. Kept in minutes so everything is easy to compare and persist. */
object ReminderOptions {
    val FIXED: List<Int> = listOf(15, 30, 60, 120, 180)
    val RANDOM_MIN: List<Int> = listOf(15, 30, 45, 60, 90, 120, 180)
    val RANDOM_MAX: List<Int> = listOf(30, 45, 60, 90, 120, 180, 240)

    const val DEFAULT_FIXED = 60
    const val DEFAULT_RANDOM_MIN = 30
    const val DEFAULT_RANDOM_MAX = 120

    fun fixedOrDefault(value: Int): Int = if (value in FIXED) value else DEFAULT_FIXED

}
