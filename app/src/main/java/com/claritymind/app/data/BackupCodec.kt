package com.claritymind.app.data

import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMode
import com.claritymind.app.domain.ReminderOptions
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** A complete, user-owned backup. The file is plain JSON and is not encrypted. */
data class BackupData(
    val exportedAt: Long,
    val habits: List<Habit>,
    val checkIns: List<CheckIn>,
    val settings: AppSettings,
)

enum class BackupError {
    EMPTY,
    INVALID_JSON,
    NOT_BACKUP,
    LEGACY_VERSION,
    UNSUPPORTED_VERSION,
    INVALID_DATA,
    TOO_LARGE,
}

class BackupFormatException(val error: BackupError) : Exception(error.name)

/**
 * Reads and writes Clarity's portable backup format. Version 2 (global schedule) is accepted
 * and converted to per-habit schedules; new files are written as version 3.
 */
object BackupCodec {
    const val FORMAT = "clarity-backup"
    const val VERSION = 3

    private const val MAX_CHECK_IN_COUNT = 25_000
    private const val MAX_TIMESTAMP = 4_102_444_800_000L // 2100-01-01T00:00:00Z

    fun encode(data: BackupData): String {
        val habits = JSONArray()
        data.habits.forEach { habit ->
            habits.put(
                JSONObject()
                    .put("id", habit.id)
                    .put("name", habit.name)
                    .put("question", habit.question)
                    .put("createdAt", habit.createdAt)
                    .put("schedule", encodeSchedule(habit.schedule)),
            )
        }

        val checkIns = JSONArray()
        data.checkIns.forEach { entry ->
            checkIns.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("habitId", entry.habitId)
                    .put("timestamp", entry.timestamp)
                    .put("yes", entry.yes),
            )
        }

        val settings = JSONObject()
            .put("themeMode", data.settings.themeMode.key)
            .put("language", data.settings.language.tag)
            .put("showStatusNotification", data.settings.showStatusNotification)

        val root = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", data.exportedAt)
            .put("habits", habits)
            .put("checkIns", checkIns)
            .put("settings", settings)
        return root.toString(2) + "\n"
    }

    fun decode(raw: String): BackupData {
        val text = raw.removePrefix("\uFEFF").trim()
        if (text.isEmpty()) fail(BackupError.EMPTY)

        val root = try {
            JSONObject(text)
        } catch (_: JSONException) {
            fail(BackupError.INVALID_JSON)
        }

        if (root.opt("format") != FORMAT) fail(BackupError.NOT_BACKUP)
        return when (numberField(root, "version")) {
            1L -> fail(BackupError.LEGACY_VERSION)
            2L -> decodeVersion2(root)
            VERSION.toLong() -> decodeVersion3(root)
            else -> fail(BackupError.UNSUPPORTED_VERSION)
        }
    }

    private fun decodeVersion3(root: JSONObject): BackupData {
        val exportedAt = numberField(root, "exportedAt", 1L, MAX_TIMESTAMP)
        val habits = decodeHabits(root.opt("habits"), fallbackSchedule = null)
        val checkIns = decodeCheckIns(root.opt("checkIns"), habits.map { it.id }.toSet())
        val json = root.opt("settings") as? JSONObject ?: fail(BackupError.INVALID_DATA)
        val settings = AppSettings(
            themeMode = decodeTheme(json),
            showStatusNotification = booleanField(json, "showStatusNotification"),
            language = decodeLanguage(json),
        )
        return BackupData(exportedAt = exportedAt, habits = habits, checkIns = checkIns, settings = settings)
    }

    /** Version 2.0 stored one global schedule in settings; copy it into every migrated habit. */
    private fun decodeVersion2(root: JSONObject): BackupData {
        val exportedAt = numberField(root, "exportedAt", 1L, MAX_TIMESTAMP)
        val json = root.opt("settings") as? JSONObject ?: fail(BackupError.INVALID_DATA)
        val legacy = decodeLegacyReminder(json)
        val habits = decodeHabits(root.opt("habits"), fallbackSchedule = legacy)
        val checkIns = decodeCheckIns(root.opt("checkIns"), habits.map { it.id }.toSet())
        val settings = AppSettings(
            themeMode = decodeTheme(json),
            showStatusNotification = booleanField(json, "showStatusNotification"),
            language = decodeLanguage(json),
        )
        return BackupData(exportedAt = exportedAt, habits = habits, checkIns = checkIns, settings = settings)
    }

    private fun decodeHabits(value: Any?, fallbackSchedule: ReminderConfig?): List<Habit> {
        val array = value as? JSONArray ?: fail(BackupError.INVALID_DATA)
        if (array.length() > HabitLimits.MAX_HABITS) fail(BackupError.INVALID_DATA)

        val seenIds = HashSet<String>(array.length())
        val habits = ArrayList<Habit>(array.length())
        for (index in 0 until array.length()) {
            val item = array.opt(index) as? JSONObject ?: fail(BackupError.INVALID_DATA)
            val id = item.opt("id") as? String ?: fail(BackupError.INVALID_DATA)
            if (!validId(id) || !seenIds.add(id)) fail(BackupError.INVALID_DATA)
            val name = item.opt("name") as? String ?: fail(BackupError.INVALID_DATA)
            val question = item.opt("question") as? String ?: fail(BackupError.INVALID_DATA)
            if (!validText(name, HabitLimits.MAX_NAME_LENGTH)) fail(BackupError.INVALID_DATA)
            if (!validText(question, HabitLimits.MAX_QUESTION_LENGTH)) fail(BackupError.INVALID_DATA)
            val createdAt = numberField(item, "createdAt", 1L, MAX_TIMESTAMP)
            val schedule = when (val raw = item.opt("schedule")) {
                is JSONObject -> decodeSchedule(raw)
                else -> fallbackSchedule ?: fail(BackupError.INVALID_DATA)
            }
            habits.add(
                Habit(id = id, name = name, question = question, createdAt = createdAt, schedule = schedule),
            )
        }
        return habits
    }

    private fun decodeSchedule(json: JSONObject): ReminderConfig {
        val mode = ReminderMode.entries.firstOrNull { it.name == stringField(json, "mode") }
            ?: fail(BackupError.INVALID_DATA)
        val interval = intField(json, "intervalMinutes")
        val randomMin = intField(json, "randomMinMinutes")
        val randomMax = intField(json, "randomMaxMinutes")
        val windowStart = intField(json, "windowStartMinute")
        val windowEnd = intField(json, "windowEndMinute")
        val dailyMinute = intField(json, "dailyMinute")
        if (interval !in ReminderOptions.FIXED) fail(BackupError.INVALID_DATA)
        if (randomMin !in ReminderOptions.RANDOM_MIN || randomMax !in ReminderOptions.RANDOM_MAX) {
            fail(BackupError.INVALID_DATA)
        }
        if (randomMin >= randomMax) fail(BackupError.INVALID_DATA)
        if (windowStart !in 0..1439 || windowEnd !in 0..1439 || dailyMinute !in 0..1439) {
            fail(BackupError.INVALID_DATA)
        }
        return ReminderConfig(
            enabled = booleanField(json, "enabled"),
            mode = mode,
            intervalMinutes = interval,
            minIntervalMinutes = randomMin,
            maxIntervalMinutes = randomMax,
            windowStartMinute = windowStart,
            windowEndMinute = windowEnd,
            dailyMinute = dailyMinute,
        )
    }

    private fun encodeSchedule(config: ReminderConfig): JSONObject =
        JSONObject()
            .put("enabled", config.enabled)
            .put("mode", config.mode.name)
            .put("intervalMinutes", config.intervalMinutes)
            .put("randomMinMinutes", config.minIntervalMinutes)
            .put("randomMaxMinutes", config.maxIntervalMinutes)
            .put("windowStartMinute", config.windowStartMinute)
            .put("windowEndMinute", config.windowEndMinute)
            .put("dailyMinute", config.dailyMinute)

    private fun decodeLegacyReminder(json: JSONObject): ReminderConfig {
        val enabled = booleanField(json, "remindersEnabled")
        val mode = when (stringField(json, "reminderMode")) {
            ReminderMode.FIXED.name -> ReminderMode.FIXED
            ReminderMode.RANDOM.name -> ReminderMode.RANDOM
            else -> fail(BackupError.INVALID_DATA)
        }
        val interval = intField(json, "intervalMinutes")
        val randomMin = intField(json, "randomMinMinutes")
        val randomMax = intField(json, "randomMaxMinutes")
        val windowStart = intField(json, "windowStartMinute")
        val windowEnd = intField(json, "windowEndMinute")
        if (interval !in ReminderOptions.FIXED) fail(BackupError.INVALID_DATA)
        if (randomMin !in ReminderOptions.RANDOM_MIN || randomMax !in ReminderOptions.RANDOM_MAX) {
            fail(BackupError.INVALID_DATA)
        }
        if (randomMin >= randomMax) fail(BackupError.INVALID_DATA)
        if (windowStart !in 0..1439 || windowEnd !in 0..1439) fail(BackupError.INVALID_DATA)
        return ReminderConfig(
            enabled = enabled,
            mode = mode,
            intervalMinutes = interval,
            minIntervalMinutes = randomMin,
            maxIntervalMinutes = randomMax,
            windowStartMinute = windowStart,
            windowEndMinute = windowEnd,
        )
    }

    private fun decodeTheme(json: JSONObject): ThemeMode {
        val name = stringField(json, "themeMode")
        return ThemeMode.entries.firstOrNull { it.key == name } ?: fail(BackupError.INVALID_DATA)
    }

    private fun decodeLanguage(json: JSONObject): AppLanguage {
        val name = stringField(json, "language")
        return AppLanguage.entries.firstOrNull { it.tag == name } ?: fail(BackupError.INVALID_DATA)
    }

    private fun decodeCheckIns(value: Any?, habitIds: Set<String>): List<CheckIn> {
        val array = value as? JSONArray ?: fail(BackupError.INVALID_DATA)
        if (array.length() > MAX_CHECK_IN_COUNT) fail(BackupError.INVALID_DATA)

        val seenIds = HashSet<String>(array.length())
        val checkIns = ArrayList<CheckIn>(array.length())
        for (index in 0 until array.length()) {
            val item = array.opt(index) as? JSONObject ?: fail(BackupError.INVALID_DATA)
            val id = item.opt("id") as? String ?: fail(BackupError.INVALID_DATA)
            val habitId = item.opt("habitId") as? String ?: fail(BackupError.INVALID_DATA)
            if (!validId(id) || !validId(habitId) || habitId !in habitIds || !seenIds.add(id)) {
                fail(BackupError.INVALID_DATA)
            }
            val timestamp = numberField(item, "timestamp", 1L, MAX_TIMESTAMP)
            val yes = item.opt("yes") as? Boolean ?: fail(BackupError.INVALID_DATA)
            checkIns.add(CheckIn(id = id, habitId = habitId, timestamp = timestamp, yes = yes))
        }
        return checkIns
    }

    private fun numberField(
        json: JSONObject,
        key: String,
        min: Long = Long.MIN_VALUE,
        max: Long = Long.MAX_VALUE,
    ): Long {
        val value = json.opt(key) as? Number ?: fail(BackupError.INVALID_DATA)
        val asDouble = value.toDouble()
        if (!asDouble.isFinite() || asDouble % 1.0 != 0.0) fail(BackupError.INVALID_DATA)
        val asLong = value.toLong()
        if (asLong < min || asLong > max) fail(BackupError.INVALID_DATA)
        return asLong
    }

    private fun intField(json: JSONObject, key: String): Int =
        numberField(json, key, min = Int.MIN_VALUE.toLong(), max = Int.MAX_VALUE.toLong()).toInt()

    private fun booleanField(json: JSONObject, key: String): Boolean =
        json.opt(key) as? Boolean ?: fail(BackupError.INVALID_DATA)

    private fun stringField(json: JSONObject, key: String): String =
        json.opt(key) as? String ?: fail(BackupError.INVALID_DATA)

    private fun validId(id: String): Boolean = id.isNotBlank() && id.length <= HabitLimits.MAX_ID_LENGTH

    private fun validText(value: String, maxLength: Int): Boolean =
        value.isNotBlank() && value.length <= maxLength

    private fun fail(error: BackupError): Nothing = throw BackupFormatException(error)
}
