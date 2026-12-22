package com.claritymind.app.domain

import com.claritymind.app.data.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HabitRotationTest {
    private val sleep = Habit(id = "sleep", name = "Sleep", question = "Slept 8 hours?", createdAt = 1L)
    private val walk = Habit(id = "walk", name = "Walk", question = "Walked today?", createdAt = 2L)
    private val water = Habit(id = "water", name = "Water", question = "Drank enough water?", createdAt = 3L)

    @Test
    fun `no habits means no question`() {
        assertNull(HabitRotation.next(emptyList(), null))
    }

    @Test
    fun `first reminder starts with the first habit`() {
        assertEquals(sleep, HabitRotation.next(listOf(sleep, walk, water), null))
    }

    @Test
    fun `unknown last habit also falls back to the first`() {
        assertEquals(sleep, HabitRotation.next(listOf(sleep, walk, water), "deleted-habit"))
    }

    @Test
    fun `habits are asked in order and wrap around`() {
        val habits = listOf(sleep, walk, water)
        assertEquals(walk, HabitRotation.next(habits, sleep.id))
        assertEquals(water, HabitRotation.next(habits, walk.id))
        assertEquals(sleep, HabitRotation.next(habits, water.id))
    }

    @Test
    fun `single habit is always selected`() {
        assertEquals(sleep, HabitRotation.next(listOf(sleep), sleep.id))
    }
}
