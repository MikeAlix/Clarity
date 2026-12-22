package com.claritymind.app.domain

import com.claritymind.app.data.Habit

/** Chooses the next habit for a scheduled or manual reminder, cycling through the list. */
object HabitRotation {
    fun next(habits: List<Habit>, lastPromptedId: String?): Habit? {
        if (habits.isEmpty()) return null
        val lastIndex = habits.indexOfFirst { it.id == lastPromptedId }
        return if (lastIndex < 0) habits.first() else habits[(lastIndex + 1) % habits.size]
    }
}
