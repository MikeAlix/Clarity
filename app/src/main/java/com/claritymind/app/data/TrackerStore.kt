package com.claritymind.app.data

import android.content.Context
import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMode
import com.claritymind.app.domain.ReminderOptions
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

data class TrackerData(
    val habits: List<Habit> = emptyList(),
    val checkIns: List<CheckIn> = emptyList(),
)

/**
 * Local store for habits and their check-ins. Everything is kept in one small JSON file so
 * replacing a backup is atomic and the app stays free of database dependencies.
 */
class TrackerStore private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val filesDir = appContext.filesDir
    private val file = File(filesDir, FILE_NAME)
    private val lock = Any()
    private var cache: TrackerData

    init {
        if (file.exists()) {
            cache = load()
        } else {
            removeLegacyData()
            cache = TrackerData()
        }
    }

    fun snapshot(): TrackerData = synchronized(lock) { cache }

    fun habits(): List<Habit> = snapshot().habits

    fun checkIns(): List<CheckIn> = snapshot().checkIns

    fun addHabit(habit: Habit): Boolean = synchronized(lock) {
        if (cache.habits.size >= HabitLimits.MAX_HABITS) return@synchronized false
        if (!validText(habit.name, HabitLimits.MAX_NAME_LENGTH) ||
            !validText(habit.question, HabitLimits.MAX_QUESTION_LENGTH) ||
            !validSchedule(habit.schedule)
        ) {
            return@synchronized false
        }
        update(cache.copy(habits = cache.habits + habit))
    }

    fun updateHabit(habit: Habit): Boolean = synchronized(lock) {
        if (!validText(habit.name, HabitLimits.MAX_NAME_LENGTH) ||
            !validText(habit.question, HabitLimits.MAX_QUESTION_LENGTH) ||
            !validSchedule(habit.schedule)
        ) {
            return@synchronized false
        }
        if (cache.habits.none { it.id == habit.id }) return@synchronized false
        update(cache.copy(habits = cache.habits.map { if (it.id == habit.id) habit else it }))
    }

    fun deleteHabit(id: String): Boolean = synchronized(lock) {
        if (cache.habits.none { it.id == id }) return@synchronized false
        update(
            cache.copy(
                habits = cache.habits.filterNot { it.id == id },
                checkIns = cache.checkIns.filterNot { it.habitId == id },
            ),
        )
    }

    fun addCheckIn(checkIn: CheckIn): Boolean = synchronized(lock) {
        if (cache.habits.none { it.id == checkIn.habitId }) return@synchronized false
        if (cache.checkIns.any { it.id == checkIn.id }) return@synchronized false
        update(
            cache.copy(
                checkIns = (cache.checkIns + checkIn).sortedByDescending { it.timestamp },
            ),
        )
    }

    fun deleteCheckIn(id: String): Boolean = synchronized(lock) {
        if (cache.checkIns.none { it.id == id }) return@synchronized false
        update(cache.copy(checkIns = cache.checkIns.filterNot { it.id == id }))
    }

    fun clearCheckIns(): Boolean = synchronized(lock) {
        update(cache.copy(checkIns = emptyList()))
    }

    fun replaceAll(habits: List<Habit>, checkIns: List<CheckIn>): Boolean = synchronized(lock) {
        val habitIds = habits.map { it.id }.toSet()
        val checkInIds = checkIns.map { it.id }.toSet()
        if (habitIds.size != habits.size || checkInIds.size != checkIns.size) return@synchronized false
        if (habits.any {
                it.id.isBlank() || it.id.length > HabitLimits.MAX_ID_LENGTH ||
                    !validText(it.name, HabitLimits.MAX_NAME_LENGTH) ||
                    !validText(it.question, HabitLimits.MAX_QUESTION_LENGTH) ||
                    !validSchedule(it.schedule)
            }
        ) {
            return@synchronized false
        }
        if (checkIns.any {
                it.id.isBlank() || it.id.length > HabitLimits.MAX_ID_LENGTH ||
                    it.habitId.length > HabitLimits.MAX_ID_LENGTH ||
                    it.habitId !in habitIds || it.timestamp <= 0L
            }
        ) {
            return@synchronized false
        }
        if (habits.any { it.createdAt <= 0L }) return@synchronized false
        val next = TrackerData(
            habits = habits,
            checkIns = checkIns.sortedByDescending { it.timestamp },
        )
        if (!persist(next)) return@synchronized false
        cache = next
        true
    }

    private fun update(next: TrackerData): Boolean {
        if (!persist(next)) return false
        cache = next
        return true
    }

    private fun load(): TrackerData {
        return try {
            val root = JSONObject(file.readText())
            val version = root.optInt("version", -1)
            if (version !in 2..STORE_VERSION) return TrackerData()
            val fallback = if (version < 3) SettingsStore(appContext).readLegacyReminders() else null
            val habits = parseHabits(root.optJSONArray("habits"), fallback)
            val habitIds = habits.map { it.id }.toSet()
            val checkIns = parseCheckIns(root.optJSONArray("checkIns"))
                .filter { it.habitId in habitIds }
                .distinctBy { it.id }
                .sortedByDescending { it.timestamp }
            TrackerData(habits = habits.distinctBy { it.id }, checkIns = checkIns)
        } catch (_: Exception) {
            TrackerData()
        }
    }

    private fun parseHabits(array: JSONArray?, fallbackSchedule: ReminderConfig?): List<Habit> {
        if (array == null) return emptyList()
        val result = ArrayList<Habit>()
        for (index in 0 until minOf(array.length(), HabitLimits.MAX_HABITS)) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id")
            val name = item.optString("name").trim()
            val question = item.optString("question").trim()
            val createdAt = item.optLong("createdAt", -1L)
            if (id.isBlank() || id.length > HabitLimits.MAX_ID_LENGTH) continue
            if (!validText(name, HabitLimits.MAX_NAME_LENGTH)) continue
            if (!validText(question, HabitLimits.MAX_QUESTION_LENGTH)) continue
            if (createdAt <= 0L) continue
            val rawSchedule = item.optJSONObject("schedule")
            val schedule = if (rawSchedule != null) {
                parseSchedule(rawSchedule) ?: continue
            } else {
                fallbackSchedule ?: ReminderConfig(mode = ReminderMode.DAILY, dailyMinute = 9 * 60)
            }
            result.add(
                Habit(id = id, name = name, question = question, createdAt = createdAt, schedule = schedule),
            )
        }
        return result
    }

    private fun parseSchedule(item: JSONObject): ReminderConfig? {
        val mode = ReminderMode.entries.firstOrNull { it.name == item.optString("mode") } ?: return null
        val schedule = ReminderConfig(
            enabled = item.optBoolean("enabled", true),
            mode = mode,
            intervalMinutes = item.optInt("intervalMinutes", 60),
            minIntervalMinutes = item.optInt("randomMinMinutes", 30),
            maxIntervalMinutes = item.optInt("randomMaxMinutes", 120),
            windowStartMinute = item.optInt("windowStartMinute", 8 * 60),
            windowEndMinute = item.optInt("windowEndMinute", 23 * 60),
            dailyMinute = item.optInt("dailyMinute", 9 * 60),
        )
        return schedule.takeIf(::validSchedule)
    }

    private fun parseCheckIns(array: JSONArray?): List<CheckIn> {
        if (array == null) return emptyList()
        val result = ArrayList<CheckIn>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id")
            val habitId = item.optString("habitId")
            val timestamp = item.optLong("timestamp", -1L)
            val yes = item.opt("yes") as? Boolean ?: continue
            if (id.isBlank() || habitId.isBlank() || timestamp <= 0L) continue
            result.add(CheckIn(id = id, habitId = habitId, timestamp = timestamp, yes = yes))
        }
        return result
    }

    private fun persist(data: TrackerData): Boolean {
        val root = JSONObject()
            .put("version", STORE_VERSION)
            .put("habits", JSONArray().apply {
                data.habits.forEach { habit ->
                    put(
                        JSONObject()
                            .put("id", habit.id)
                            .put("name", habit.name)
                            .put("question", habit.question)
                            .put("createdAt", habit.createdAt)
                            .put(
                                "schedule",
                                JSONObject()
                                    .put("enabled", habit.schedule.enabled)
                                    .put("mode", habit.schedule.mode.name)
                                    .put("intervalMinutes", habit.schedule.intervalMinutes)
                                    .put("randomMinMinutes", habit.schedule.minIntervalMinutes)
                                    .put("randomMaxMinutes", habit.schedule.maxIntervalMinutes)
                                    .put("windowStartMinute", habit.schedule.windowStartMinute)
                                    .put("windowEndMinute", habit.schedule.windowEndMinute)
                                    .put("dailyMinute", habit.schedule.dailyMinute),
                            ),
                    )
                }
            })
            .put("checkIns", JSONArray().apply {
                data.checkIns.forEach { checkIn ->
                    put(
                        JSONObject()
                            .put("id", checkIn.id)
                            .put("habitId", checkIn.habitId)
                            .put("timestamp", checkIn.timestamp)
                            .put("yes", checkIn.yes),
                    )
                }
            })
        return try {
            val temp = File(filesDir, "$FILE_NAME.tmp")
            temp.writeText(root.toString())
            if (!temp.renameTo(file)) {
                file.writeText(root.toString())
                temp.delete()
            }
            true
        } catch (_: IOException) {
            false
        }
    }

    /** Version 1.x stored a different, test-only data format. Version 2.0 starts clean. */
    private fun removeLegacyData() {
        listOf("answers.json", "answers.json.tmp").forEach { name ->
            val legacy = File(filesDir, name)
            if (legacy.exists()) legacy.delete()
        }
    }

    companion object {
        private const val FILE_NAME = "tracker.json"
        private const val STORE_VERSION = 3

        private fun validText(value: String, maxLength: Int): Boolean =
            value.isNotBlank() && value.length <= maxLength

        private fun validSchedule(schedule: ReminderConfig): Boolean =
            schedule.intervalMinutes in ReminderOptions.FIXED &&
                schedule.minIntervalMinutes in ReminderOptions.RANDOM_MIN &&
                schedule.maxIntervalMinutes in ReminderOptions.RANDOM_MAX &&
                schedule.minIntervalMinutes < schedule.maxIntervalMinutes &&
                schedule.windowStartMinute in 0..1439 &&
                schedule.windowEndMinute in 0..1439 &&
                schedule.dailyMinute in 0..1439

        @Volatile
        private var instance: TrackerStore? = null

        fun get(context: Context): TrackerStore =
            instance ?: synchronized(this) {
                instance ?: TrackerStore(context.applicationContext).also { instance = it }
            }
    }
}
