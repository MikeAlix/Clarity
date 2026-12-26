package com.claritymind.app.reminder

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

data class NativeSchedule(
    val enabled: Boolean = true,
    val mode: String = "DAILY",
    val intervalMinutes: Int = 60,
    val randomMinMinutes: Int = 30,
    val randomMaxMinutes: Int = 120,
    val windowStartMinute: Int = 8 * 60,
    val windowEndMinute: Int = 23 * 60,
    val dailyMinute: Int = 9 * 60,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("mode", mode)
        .put("intervalMinutes", intervalMinutes)
        .put("randomMinMinutes", randomMinMinutes)
        .put("randomMaxMinutes", randomMaxMinutes)
        .put("windowStartMinute", windowStartMinute)
        .put("windowEndMinute", windowEndMinute)
        .put("dailyMinute", dailyMinute)

    companion object {
        fun fromJson(json: JSONObject?): NativeSchedule {
            val fallback = NativeSchedule()
            if (json == null) return fallback
            return NativeSchedule(
                enabled = json.optBoolean("enabled", fallback.enabled),
                mode = json.optString("mode", fallback.mode),
                intervalMinutes = json.optInt("intervalMinutes", fallback.intervalMinutes),
                randomMinMinutes = json.optInt("randomMinMinutes", fallback.randomMinMinutes),
                randomMaxMinutes = json.optInt("randomMaxMinutes", fallback.randomMaxMinutes),
                windowStartMinute = json.optInt("windowStartMinute", fallback.windowStartMinute),
                windowEndMinute = json.optInt("windowEndMinute", fallback.windowEndMinute),
                dailyMinute = json.optInt("dailyMinute", fallback.dailyMinute),
            )
        }
    }
}

data class NativeHabit(
    val id: String,
    val name: String,
    val question: String,
    val createdAt: Long,
    val schedule: NativeSchedule,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("question", question)
        .put("createdAt", createdAt)
        .put("schedule", schedule.toJson())

    companion object {
        fun fromJson(json: JSONObject, fallbackSchedule: NativeSchedule? = null): NativeHabit = NativeHabit(
            id = json.optString("id"),
            name = json.optString("name"),
            question = json.optString("question"),
            createdAt = json.optLong("createdAt", 0L),
            schedule = json.optJSONObject("schedule")?.let { NativeSchedule.fromJson(it) } ?: fallbackSchedule ?: NativeSchedule(),
        )
    }
}

data class NativeCheckIn(
    val id: String,
    val habitId: String,
    val timestamp: Long,
    val yes: Boolean,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("habitId", habitId)
        .put("timestamp", timestamp)
        .put("yes", yes)

    companion object {
        fun fromJson(json: JSONObject): NativeCheckIn = NativeCheckIn(
            id = json.optString("id"),
            habitId = json.optString("habitId"),
            timestamp = json.optLong("timestamp", 0L),
            yes = json.opt("yes") as? Boolean ?: true,
        )
    }
}

data class NativeSettings(
    val themeMode: String = "system",
    val language: String = "system",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("themeMode", themeMode)
        .put("language", language)

    companion object {
        fun fromJson(json: JSONObject?): NativeSettings {
            val fallback = NativeSettings()
            if (json == null) return fallback
            return NativeSettings(
                themeMode = json.optString("themeMode", fallback.themeMode),
                language = json.optString("language", fallback.language),
            )
        }
    }
}

data class NativeState(
    val habits: List<NativeHabit> = emptyList(),
    val checkIns: List<NativeCheckIn> = emptyList(),
    val settings: NativeSettings = NativeSettings(),
    val onboardingShown: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("version", 1)
        .put("habits", JSONArray().apply { habits.forEach { put(it.toJson()) } })
        .put("checkIns", JSONArray().apply { checkIns.forEach { put(it.toJson()) } })
        .put("settings", settings.toJson())
        .put("onboardingShown", onboardingShown)

    companion object {
        fun fromJson(json: JSONObject): NativeState {
            val habits = mutableListOf<NativeHabit>()
            json.optJSONArray("habits")?.let { array ->
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)?.let { habits.add(NativeHabit.fromJson(it)) }
                }
            }
            val checkIns = mutableListOf<NativeCheckIn>()
            json.optJSONArray("checkIns")?.let { array ->
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)?.let { checkIns.add(NativeCheckIn.fromJson(it)) }
                }
            }
            checkIns.sortByDescending { it.timestamp }
            return NativeState(
                habits = habits,
                checkIns = checkIns,
                settings = NativeSettings.fromJson(json.optJSONObject("settings")),
                onboardingShown = json.optBoolean("onboardingShown", false),
            )
        }
    }
}

object NativeStateStore {
    private const val FILE_NAME = "clarity_flutter_state.json"
    private const val LEGACY_TRACKER = "tracker.json"
    private const val LEGACY_PREFS = "clarity_prefs"

    private fun filesDir(context: Context) = context.applicationContext.filesDir

    fun load(context: Context): NativeState {
        val app = context.applicationContext
        val file = File(filesDir(app), FILE_NAME)
        if (file.exists()) {
            return try {
                NativeState.fromJson(JSONObject(file.readText()))
            } catch (_: Exception) {
                NativeState()
            }
        }
        val migrated = migrateLegacy(app)
        writeState(app, migrated)
        return migrated
    }

    fun writeJson(context: Context, json: String): NativeState {
        val state = NativeState.fromJson(JSONObject(json))
        writeState(context.applicationContext, state)
        return state
    }

    fun writeState(context: Context, state: NativeState) {
        val dir = filesDir(context.applicationContext)
        val file = File(dir, FILE_NAME)
        val temp = File(dir, "$FILE_NAME.tmp")
        try {
            temp.writeText(state.toJson().toString())
            if (!temp.renameTo(file)) {
                file.writeText(state.toJson().toString())
                temp.delete()
            }
        } catch (_: IOException) {
            // Keep the old file if the device is temporarily out of space.
        }
    }

    private fun migrateLegacy(context: Context): NativeState {
        val prefs = context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
        val settings = NativeSettings(
            themeMode = prefs.getString("theme_mode", null) ?: "system",
            language = prefs.getString("language", null) ?: "system",
        )
        val onboardingShown = prefs.getBoolean("onboarding_shown", false)
        val legacyFile = File(filesDir(context), LEGACY_TRACKER)
        if (!legacyFile.exists()) {
            return NativeState(settings = settings, onboardingShown = onboardingShown)
        }
        return try {
            val root = JSONObject(legacyFile.readText())
            val version = root.optInt("version", -1)
            val fallback = if (version == 2) legacySchedule(prefs) else null
            val habits = mutableListOf<NativeHabit>()
            root.optJSONArray("habits")?.let { array ->
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)?.let { item ->
                        val habit = NativeHabit.fromJson(item, fallbackSchedule = fallback)
                        if (habit.id.isNotEmpty() && habit.name.isNotBlank() && habit.question.isNotBlank()) {
                            habits.add(habit)
                        }
                    }
                }
            }
            val checkIns = mutableListOf<NativeCheckIn>()
            root.optJSONArray("checkIns")?.let { array ->
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)?.let { item ->
                        val entry = NativeCheckIn.fromJson(item)
                        if (entry.id.isNotEmpty() && entry.habitId.isNotEmpty() && entry.timestamp > 0) {
                            checkIns.add(entry)
                        }
                    }
                }
            }
            val habitIds = habits.map { it.id }.toSet()
            checkIns.removeAll { it.habitId !in habitIds }
            checkIns.sortByDescending { it.timestamp }
            NativeState(
                habits = habits.distinctBy { it.id },
                checkIns = checkIns.distinctBy { it.id },
                settings = settings,
                onboardingShown = onboardingShown,
            )
        } catch (_: Exception) {
            NativeState(settings = settings, onboardingShown = onboardingShown)
        }
    }

    private fun legacySchedule(prefs: android.content.SharedPreferences): NativeSchedule {
        val interval = prefs.getInt("interval_minutes", 60)
        val fixed = if (interval in listOf(15, 30, 60, 120, 180)) interval else 60
        var randomMin = prefs.getInt("random_min_minutes", 30).coerceIn(15, 180)
        var randomMax = prefs.getInt("random_max_minutes", 120).coerceIn(30, 240)
        if (randomMin >= randomMax) {
            randomMin = 30
            randomMax = 120
        }
        val randomMode = prefs.getString("reminder_mode", null) == "RANDOM"
        return NativeSchedule(
            enabled = prefs.getBoolean("reminders_enabled", true),
            mode = if (randomMode) "RANDOM" else "FIXED",
            intervalMinutes = fixed,
            randomMinMinutes = randomMin,
            randomMaxMinutes = randomMax,
            windowStartMinute = prefs.getInt("window_start_minute", 8 * 60).coerceIn(0, 1439),
            windowEndMinute = prefs.getInt("window_end_minute", 23 * 60).coerceIn(0, 1439),
            dailyMinute = 9 * 60,
        )
    }
}
