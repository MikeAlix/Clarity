package com.claritymind.app.data

import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMode
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCodecTest {
    private val sleep = Habit(
        id = "sleep",
        name = "Sleep control",
        question = "Did you sleep 8 hours today?",
        createdAt = 1_796_000_000_000L,
    )
    private val walk = Habit(
        id = "walk",
        name = "Daily walk",
        question = "Did you walk today?",
        createdAt = 1_796_000_100_000L,
    )
    private val sample = BackupData(
        exportedAt = 1_797_000_000_000L,
        habits = listOf(sleep, walk),
        checkIns = listOf(
            CheckIn(id = "later", habitId = "sleep", timestamp = 1_796_999_000_000L, yes = true),
            CheckIn(id = "earlier", habitId = "walk", timestamp = 1_796_000_000_000L, yes = false),
        ),
        settings = AppSettings(
            reminders = ReminderConfig(
                enabled = true,
                mode = ReminderMode.RANDOM,
                intervalMinutes = 30,
                minIntervalMinutes = 45,
                maxIntervalMinutes = 120,
                windowStartMinute = 1320,
                windowEndMinute = 360,
            ),
            themeMode = ThemeMode.DARK,
            showStatusNotification = false,
            language = AppLanguage.ENGLISH,
        ),
    )

    private fun encoded(): JSONObject = JSONObject(BackupCodec.encode(sample))

    private fun mutated(block: (JSONObject) -> Unit): String {
        val root = encoded()
        block(root)
        return root.toString()
    }

    private fun assertError(expected: BackupError, text: String) {
        val error = assertThrows(BackupFormatException::class.java) {
            BackupCodec.decode(text)
        }
        assertEquals(expected, error.error)
    }

    @Test
    fun `round trip keeps habits, check-ins, export time and settings`() {
        assertEquals(sample, BackupCodec.decode(BackupCodec.encode(sample)))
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
    fun `encoded backup uses version two envelope`() {
        val root = encoded()
        assertEquals("clarity-backup", root.getString("format"))
        assertEquals(2, root.getInt("version"))
        assertEquals(sample.exportedAt, root.getLong("exportedAt"))

        val habit = root.getJSONArray("habits").getJSONObject(0)
        assertEquals("sleep", habit.getString("id"))
        assertEquals("Sleep control", habit.getString("name"))
        assertEquals("Did you sleep 8 hours today?", habit.getString("question"))

        val checkIn = root.getJSONArray("checkIns").getJSONObject(0)
        assertEquals("later", checkIn.getString("id"))
        assertEquals("sleep", checkIn.getString("habitId"))
        assertEquals(true, checkIn.getBoolean("yes"))

        val settings = root.getJSONObject("settings")
        assertEquals("RANDOM", settings.getString("reminderMode"))
        assertEquals("dark", settings.getString("themeMode"))
        assertEquals("en", settings.getString("language"))
        assertEquals(false, settings.getBoolean("showStatusNotification"))
        assertEquals(1320, settings.getInt("windowStartMinute"))
        assertEquals(360, settings.getInt("windowEndMinute"))
        assertEquals(false, root.has("answers"))
    }

    @Test
    fun `utf8 bom, whitespace and unknown fields are accepted`() {
        val root = encoded()
        root.put("futureField", "value")
        root.getJSONArray("habits").getJSONObject(0).put("note", "extra")
        root.getJSONObject("settings").put("futureSetting", 42)
        val text = "\uFEFF  " + root.toString() + "\n\t"
        assertEquals(sample, BackupCodec.decode(text))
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
        assertError(BackupError.UNSUPPORTED_VERSION, mutated { it.put("version", 3) })
        assertError(BackupError.INVALID_DATA, mutated { it.put("version", "2") })
        assertError(BackupError.INVALID_DATA, mutated { it.put("version", 2.5) })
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
            mutated { it.getJSONArray("habits").getJSONObject(0).put("name", "  ") },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONArray("habits").getJSONObject(0).remove("question") },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONArray("habits").getJSONObject(0).put("name", "x".repeat(HabitLimits.MAX_NAME_LENGTH + 1)) },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONArray("habits").getJSONObject(0).put("createdAt", 0) },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONArray("habits").getJSONObject(1).put("id", "sleep") },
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
            mutated { it.getJSONObject("settings").put("remindersEnabled", 1) },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONObject("settings").put("reminderMode", "SOMETIMES") },
        )
    }

    @Test
    fun `schedule values outside supported choices are rejected`() {
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONObject("settings").put("intervalMinutes", 45) },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONObject("settings").put("randomMinMinutes", 50) },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONObject("settings").put("randomMaxMinutes", 100) },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated {
                it.getJSONObject("settings")
                    .put("randomMinMinutes", 120)
                    .put("randomMaxMinutes", 120)
            },
        )
    }

    @Test
    fun `window, theme, language and status settings are validated`() {
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONObject("settings").put("windowStartMinute", -1) },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONObject("settings").put("windowEndMinute", 1440) },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONObject("settings").put("themeMode", "neon") },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONObject("settings").put("language", "de") },
        )
        assertError(
            BackupError.INVALID_DATA,
            mutated { it.getJSONObject("settings").put("showStatusNotification", "yes") },
        )
    }

    @Test
    fun `all fixed intervals, themes and languages decode`() {
        val root = encoded()
        val settings = root.getJSONObject("settings")
        for (interval in listOf(15, 30, 60, 120, 180)) {
            settings.put("intervalMinutes", interval)
            settings.put("windowStartMinute", 0)
            settings.put("windowEndMinute", 0)
            for (theme in ThemeMode.entries) {
                settings.put("themeMode", theme.key)
                for (language in AppLanguage.entries) {
                    settings.put("language", language.tag)
                    val decoded = BackupCodec.decode(root.toString())
                    assertEquals(interval, decoded.settings.reminders.intervalMinutes)
                    assertEquals(theme, decoded.settings.themeMode)
                    assertEquals(language, decoded.settings.language)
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
