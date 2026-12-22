package com.claritymind.app.reminder

import android.content.Context
import com.claritymind.app.data.Habit
import com.claritymind.app.data.SettingsStore
import com.claritymind.app.data.TrackerStore
import com.claritymind.app.domain.HabitRotation

/** Selects habits in turn and posts their questions. */
object CheckInPrompter {
    fun nextHabit(context: Context): Habit? {
        val app = context.applicationContext
        val lastPrompted = app.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(SettingsStore.KEY_LAST_PROMPTED_HABIT, null)
        return HabitRotation.next(TrackerStore.get(app).habits(), lastPrompted)
    }

    fun promptNext(context: Context): Boolean {
        val app = context.applicationContext
        val habit = nextHabit(app) ?: return false
        val shown = NotificationHelper.showCheckIn(app, habit)
        if (shown) {
            app.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(SettingsStore.KEY_LAST_PROMPTED_HABIT, habit.id)
                .apply()
            StatusNotifier.update(app)
        }
        return shown
    }
}
