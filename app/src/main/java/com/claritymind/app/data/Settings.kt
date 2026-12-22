package com.claritymind.app.data

import android.content.Context
import android.content.SharedPreferences
import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMode
import com.claritymind.app.domain.ReminderOptions

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppLanguage(val tag: String) {
    SYSTEM("system"),
    RUSSIAN("ru"),
    ENGLISH("en");

    companion object {
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: SYSTEM
    }
}

data class AppSettings(
    val reminders: ReminderConfig = ReminderConfig(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val showStatusNotification: Boolean = true,
    val language: AppLanguage = AppLanguage.SYSTEM,
)

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): AppSettings {
        val fixedInterval = ReminderOptions.fixedOrDefault(prefs.getInt(KEY_INTERVAL, ReminderOptions.DEFAULT_FIXED))

        var randomMin = prefs.getInt(KEY_MIN_INTERVAL, ReminderOptions.DEFAULT_RANDOM_MIN).coerceIn(15, 180)
        var randomMax = prefs.getInt(KEY_MAX_INTERVAL, ReminderOptions.DEFAULT_RANDOM_MAX).coerceIn(30, 240)
        if (randomMin >= randomMax) {
            randomMin = ReminderOptions.DEFAULT_RANDOM_MIN
            randomMax = ReminderOptions.DEFAULT_RANDOM_MAX
        }

        return AppSettings(
            reminders = ReminderConfig(
                enabled = prefs.getBoolean(KEY_ENABLED, true),
                mode = if (prefs.getString(KEY_MODE, null) == ReminderMode.RANDOM.name) {
                    ReminderMode.RANDOM
                } else {
                    ReminderMode.FIXED
                },
                intervalMinutes = fixedInterval,
                minIntervalMinutes = randomMin,
                maxIntervalMinutes = randomMax,
                windowStartMinute = prefs.getInt(KEY_WINDOW_START, 8 * 60).coerceIn(0, 1439),
                windowEndMinute = prefs.getInt(KEY_WINDOW_END, 23 * 60).coerceIn(0, 1439),
            ),
            themeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME, null)),
            showStatusNotification = prefs.getBoolean(KEY_SHOW_STATUS, true),
            language = AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE, null)),
        )
    }

    fun write(settings: AppSettings) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, settings.reminders.enabled)
            .putString(KEY_MODE, settings.reminders.mode.name)
            .putInt(KEY_INTERVAL, settings.reminders.intervalMinutes)
            .putInt(KEY_MIN_INTERVAL, settings.reminders.minIntervalMinutes)
            .putInt(KEY_MAX_INTERVAL, settings.reminders.maxIntervalMinutes)
            .putInt(KEY_WINDOW_START, settings.reminders.windowStartMinute)
            .putInt(KEY_WINDOW_END, settings.reminders.windowEndMinute)
            .putString(KEY_THEME, settings.themeMode.key)
            .putBoolean(KEY_SHOW_STATUS, settings.showStatusNotification)
            .putString(KEY_LANGUAGE, settings.language.tag)
            .apply()
    }

    /** The reliability onboarding dialog is shown once, on the first launch. */
    fun isOnboardingShown(): Boolean = prefs.getBoolean(KEY_ONBOARDING_SHOWN, false)

    fun markOnboardingShown() {
        prefs.edit().putBoolean(KEY_ONBOARDING_SHOWN, true).apply()
    }

    companion object {
        const val PREFS_NAME = "clarity_prefs"
        const val KEY_ENABLED = "reminders_enabled"
        const val KEY_MODE = "reminder_mode"
        const val KEY_INTERVAL = "interval_minutes"
        const val KEY_MIN_INTERVAL = "random_min_minutes"
        const val KEY_MAX_INTERVAL = "random_max_minutes"
        const val KEY_WINDOW_START = "window_start_minute"
        const val KEY_WINDOW_END = "window_end_minute"
        const val KEY_THEME = "theme_mode"
        const val KEY_SHOW_STATUS = "show_status_notification"
        const val KEY_LANGUAGE = "language"
        const val KEY_ONBOARDING_SHOWN = "onboarding_shown"
        const val KEY_NEXT_TRIGGER = "next_trigger_at"
        const val KEY_LAST_PROMPTED_HABIT = "last_prompted_habit"
    }
}
