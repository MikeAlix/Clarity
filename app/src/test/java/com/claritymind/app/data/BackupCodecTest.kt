package com.claritymind.app.data

import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMode
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {
    private val sleep = Habit(
        id = "sleep",
        name = "Sleep control",
        question = "Did you sleep 8 hours today?",
        createdAt = 1_796_000_000_000L,
        schedule = ReminderConfig(
            enabled = true,
            mode = ReminderMode.DAILY,
            intervalMinutes = 60,
            minIntervalMinutes = 30,
            maxIntervalMinutes = 120,
            windowStartMinute = 8 * 60,
            windowEndMinute = 23 * 60,
            dailyMinute = 7 * 60 + 30,
        ),
    )
    private val walk = Habit(
        id = "walk",
        name = "Daily walk",
        question = "Did you walk today?",
        createdAt = 1_796_000_100_000L,
        schedule = ReminderConfig(
            enabled = false,
            mode = ReminderMode.RANDOM,
            intervalMinutes = 30,
            minIntervalMinutes = 45,
            maxIntervalMinutes = 120,
            windowStartMinute = 1320,
            windowEndMinute = 360,
            dailyMinute = 9 * 60,
        ),
    )
    private val sample = BackupData(
        exportedAt = 1_797_000_000_000L,
        habits = listOf(sleep, walk),
        checkIns = listOf(
            CheckIn(id = "later", habitId = "sleep", timestamp = 1_796_999_000_000L, yes = true),
            CheckIn(id = "earlier", habitId = "walk", timestamp = 1_796_000_000_000L, yes = false),
        ),
        settings = AppSettings(
            themeMode = ThemeMode.DARK,
            language = AppLanguage.ENGLISH,
        ),
    )

    private fun encoded(): JSONObject = JSONObject(BackupCodec.encode(sample))

    private fun mutated(block: (JSONObject) -> Unit): String {
        val root = encoded()
        block(root)
        return root.toString()
    }

    private fun firstHabit(root: JSONObject): JSONObject =
        root.getJSONArray("habits").getJSONObject(0)

    private fun firstSchedule(root: JSONObject): JSONObject = firstHabit(root).getJSONObject("schedule")

    private fun assertError(expected: BackupError, text: String) {
        val error = assertThrows(BackupFormatException::class.java) {
            BackupCodec.decode(text)
        }
        assertEquals(expected, error.error)
    }

    @Test
    fun `round trip keeps habits, each schedule, check-ins and settings`() {
        val decoded = BackupCodec.decode(BackupCodec.encode(sample))
        assertEquals(sample, decoded)
        assertEquals(ReminderMode.DAILY, decoded.habits[0].schedule.mode)
        assertEquals(450, decoded.habits[0].schedule.dailyMinute)
        assertEquals(ReminderMode.RANDOM, decoded.habits[1].schedule.mode)
        assertEquals(false, decoded.habits[1].schedule.enabled)
    }

    @Test
    fun `empty habit list round trips with default settings`() {
        val empty = BackupData(
            exportedAt = 1_797_000_000_000L,
            habits = emptyList(),
            checkIns = emptyList(),
            settings = AppSettings(),
        )
        assertEquals(empty, BackupCodec.decode(BackupCodec.encode(empty)))
    }

    @Test
    fun `encoded backup uses version four envelope and per-habit schedules`() {
        val root = encoded()
        assertEquals("clarity-backup", root.getString("format"))
        assertEquals(4, root.getInt("version"))
        assertEquals(sample.exportedAt, root.getLong("exportedAt"))

        val habit = firstHabit(root)
        assertEquals("sleep", habit.getString("id"))
        assertEquals("Sleep control", habit.getString("name"))
        assertEquals("Did you sleep 8 hours today?", habit.getString("question"))

        val schedule = habit.getJSONObject("schedule")
        assertEquals(true, schedule.getBoolean("enabled"))
        assertEquals("DAILY", schedule.getString("mode"))
        assertEquals(450, schedule.getInt("dailyMinute"))

        val second = root.getJSONArray("habits").getJSONObject(1).getJSONObject("schedule")
        assertEquals(false, second.getBoolean("enabled"))
        assertEquals("RANDOM", second.getString("mode"))
        assertEquals(45, second.getInt("randomMinMinutes"))
        assertEquals(120, second.getInt("randomMaxMinutes"))
        assertEquals(1320, second.getInt("windowStartMinute"))
        assertEquals(360, second.getInt("windowEndMinute"))

        val settings = root.getJSONObject("settings")
        assertEquals("dark", settings.getString("themeMode"))
        assertEquals("en", settings.getString("language"))
        assertFalse(settings.has("showStatusNotification"))
        assertFalse(settings.has("remindersEnabled"))
        assertFalse(settings.has("reminderMode"))
        assertFalse(root.has("answers"))
    }

    @Test
    fun `utf8 bom, whitespace and unknown fields are accepted`() {
        val root = encoded()
        root.put("futureField", "value")
        firstHabit(root).put("note", "extra")
        root.getJSONObject("settings").put("futureSetting", 42)
        val text = "\uFEFF  " + root.toString() + "\n\t"
        assertEquals(sample, BackupCodec.decode(text))
    }

    @Test
    fun `version two backup migrates global schedule to every habit`() {
        val legacy = JSONObject()
            .put("format", "clarity-backup")
            .put("version", 2)
            .put("exportedAt", 1_797_000_000_000L)
            .put(
                "habits",
                JSONArray().put(
                    JSONObject()
                        .put("id", "sleep")
                        .put("name", "Sleep")
                        .put("question", "Slept well?")
                        .put("createdAt", 1_796_000_000_000L),
                ),
            )
            .put(
                "checkIns",
                JSONArray().put(
                    JSONObject()
                        .put("id", "c1")
                        .put("habitId", "sleep")
                        .put("timestamp", 1_796_000_100_000L)
                        .put("yes", true),
                ),
            )
            .put(
                "settings",
                JSONObject()
                    .put("remindersEnabled", true)
                    .put("reminderMode", "RANDOM")
                    .put("intervalMinutes", 30)
                    .put("randomMinMinutes", 45)
                    .put("randomMaxMinutes", 120)
                    .put("windowStartMinute", 480)
                    .put("windowEndMinute", 1380)
                    .put("themeMode", "light")
                    .put("language", "ru")
                    .put("showStatusNotification", false),
            )

        val decoded = BackupCodec.decode(legacy.toString())
        assertEquals(1, decoded.habits.size)
        assertEquals(
            ReminderConfig(
                enabled = true,
                mode = ReminderMode.RANDOM,
                intervalMinutes = 30,
                minIntervalMinutes = 45,
                maxIntervalMinutes = 120,
                windowStartMinute = 480,
                windowEndMinute = 1380,
                dailyMinute = 9 * 60,
            ),
            decoded.habits.single().schedule,
        )
        assertEquals(
            AppSettings(
                themeMode = ThemeMode.LIGHT,
                language = AppLanguage.RUSSIAN,
            ),
            decoded.settings,
        )

        val upgraded = JSONObject(BackupCodec.encode(decoded))
        assertEquals(4, upgraded.getInt("version"))
        assertFalse(upgraded.getJSONObject("settings").has("remindersEnabled"))
        assertTrue(firstHabit(upgraded).has("schedule"))
    }

    @Test
    fun `empty and malformed json are rejected`() {
        assertError(BackupError.EMPTY, "   \n")
        assertError(BackupError.INVALID_JSON, "{not json")
        assertError(BackupError.INVALID_JSON, "[1, 2, 3]")
        assertError(BackupError.INVALID_JSON, "null")
    }

    @Test
    fun `foreign files are rejected`() {
        assertError(BackupError.NOT_BACKUP, mutated { it.put("format", "something-else") })
        assertError(BackupError.NOT_BACKUP, JSONObject().toString())
    }

    @Test
    fun `old and unsupported versions are distinguished`() {
        assertError(BackupError.LEGACY_VERSION, mutated { it.put("version", 1) })
        assertError(BackupError.UNSUPPORTED_VERSION, mutated { it.put("version", 5) })
        assertError(BackupError.INVALID_DATA, mutated { it.put("version", "4") })
        assertError(BackupError.INVALID_DATA, mutated { it.put("version", 4.5) })
    }

    @Test
    fun `version three backup is accepted and removed status field is ignored`() {
        val root = encoded()
        root.put("version", 3)
        root.getJSONObject("settings").put("showStatusNotification", "anything")
        assertEquals(sample, BackupCodec.decode(root.toString()))
    }

    @Test
    fun `invalid export time is rejected`() {
        assertError(BackupError.INVALID_DATA, mutated { it.put("exportedAt", 0) })
        assertError(BackupError.INVALID_DATA, mutated { it.put("exportedAt", -5) })
        assertError(BackupError.INVALID_DATA, mutated { it.remove("exportedAt") })
    }

    @Test
    fun `habits must be a valid list with unique ids and non-empty texts`() {
        assertError(BackupError.INVALID_DATA, mutated { it.put("habits", "nope") })
        assertError(BackupError.INVALID_DATA, mutated { it.getJSONArray("habits").put("nope") })
        assertError(
            BackupError.INVALID_DATA,
            mutated { firstHabit(it).put("name", "  ") },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { firstHabit(it).remove("question") },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { firstHabit(it).put("name", "x".repeat(HabitLimits.MAX_NAME_LENGTH + 1)) },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { firstHabit(it).put("createdAt", 0) },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONArray("habits").getJSONObject(1).put("id", "sleep") },
        )
    }

    @Test
    fun `every habit schedule is validated`() {
        assertError(BackupError.INVALID_DATA, mutated { firstHabit(it).remove("schedule") })
        assertError(BackupError.INVALID_DATA, mutated { firstSchedule(it).put("mode", "WEEKLY") })
        assertError(BackupError.INVALID_DATA, mutated { firstSchedule(it).put("enabled", "yes") })
        assertError(BackupError.INVALID_DATA, mutated { firstSchedule(it).put("dailyMinute", 1440) })
        assertError(BackupError.INVALID_DATA, mutated { firstSchedule(it).put("windowStartMinute", -1) })
        assertError(BackupError.INVALID_DATA, mutated { firstSchedule(it).put("windowEndMinute", 1440) })
        assertError(BackupError.INVALID_DATA, mutated { firstSchedule(it).put("intervalMinutes", 45) })
        assertError(BackupError.INVALID_DATA, mutated { firstSchedule(it).put("randomMinMinutes", 50) })
        assertError(BackupError.INVALID_DATA, mutated { firstSchedule(it).put("randomMaxMinutes", 100) })
        assertError(
            BackupError.INVALID_DATA,
            mutated {
                firstSchedule(it)
                    .put("randomMinMinutes", 120)
                    .put("randomMaxMinutes", 120)
            },
        )
    }

    @Test
    fun `check-ins must use boolean yes and reference an existing habit`() {
        assertError(BackupError.INVALID_DATA, mutated { it.put("checkIns", "nope") })
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONArray("checkIns").getJSONObject(0).put("yes", "true") },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONArray("checkIns").getJSONObject(0).remove("yes") },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONArray("checkIns").getJSONObject(0).put("habitId", "missing") },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONArray("checkIns").getJSONObject(0).put("timestamp", 0) },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONArray("checkIns").getJSONObject(0).put("id", "earlier") },
        )
    }

    @Test
    fun `settings must be present and strictly typed`() {
        assertError(BackupError.INVALID_DATA, mutated { it.remove("settings") })
        assertError(BackupError.INVALID_DATA, mutated { it.put("settings", "nope") })
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONObject("settings").put("themeMode", "neon") },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONObject("settings").put("language", "de") },
        )
    }

    @Test
    fun `all modes, intervals, themes and languages decode`() {
        val root = encoded()
        val settings = root.getJSONObject("settings")
        for (mode in ReminderMode.entries) {
            firstSchedule(root).put("mode", mode.name)
            for (interval in listOf(15, 30, 60, 120, 180)) {
                firstSchedule(root).put("intervalMinutes", interval)
                firstSchedule(root).put("windowStartMinute", 0)
                firstSchedule(root).put("windowEndMinute", 0)
                for (theme in ThemeMode.entries) {
                    settings.put("themeMode", theme.key)
                    for (language in AppLanguage.entries) {
                        settings.put("language", language.tag)
                        val decoded = BackupCodec.decode(root.toString())
                        val schedule = decoded.habits[0].schedule
                        assertEquals(mode, schedule.mode)
                        assertEquals(interval, schedule.intervalMinutes)
                        assertEquals(theme, decoded.settings.themeMode)
                        assertEquals(language, decoded.settings.language)
                    }
                }
            }
        }
    }

    @Test
    fun `empty arrays are valid even with no habits`() {
        val root = encoded()
        root.put("habits", JSONArray())
        root.put("checkIns", JSONArray())
        val decoded = BackupCodec.decode(root.toString())
        assertEquals(emptyList<Habit>(), decoded.habits)
        assertEquals(emptyList<CheckIn>(), decoded.checkIns)
    }
}
