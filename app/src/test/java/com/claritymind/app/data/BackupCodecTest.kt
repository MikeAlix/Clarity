package com.claritymind.app.data

import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMode
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {
    private val sample = BackupData(
        exportedAt = 1_797_000_000_000L,
        answers = listOf(
            Answer(id = "later", timestamp = 1_796_999_000_000L, sober = true),
            Answer(id = "earlier", timestamp = 1_796_000_000_000L, sober = false),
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
        ),
    )

    private fun encoded(): JSONObject = JSONObject(BackupCodec.encode(sample))

    private fun assertInvalid(text: String, expectedMessagePart: String) {
        val error = assertThrows(BackupFormatException::class.java) {
            BackupCodec.decode(text)
        }
        assertTrue(
            "Ожидалось сообщение с «$expectedMessagePart», получено: ${error.message}",
            error.message.orEmpty().contains(expectedMessagePart),
        )
    }

    @Test
    fun `round trip keeps answers exported time and all settings`() {
        val restored = BackupCodec.decode(BackupCodec.encode(sample))
        assertEquals(sample, restored)
    }

    @Test
    fun `empty history and default settings round trip`() {
        val empty = BackupData(
            exportedAt = 1_797_000_000_000L,
            answers = emptyList(),
            settings = AppSettings(),
        )
        assertEquals(empty, BackupCodec.decode(BackupCodec.encode(empty)))
    }

    @Test
    fun `encoded backup has documented envelope and values`() {
        val root = encoded()
        assertEquals("clarity-backup", root.getString("format"))
        assertEquals(1, root.getInt("version"))
        assertEquals(sample.exportedAt, root.getLong("exportedAt"))

        val first = root.getJSONArray("answers").getJSONObject(0)
        assertEquals("later", first.getString("id"))
        assertEquals(1_796_999_000_000L, first.getLong("timestamp"))
        assertEquals(true, first.getBoolean("sober"))

        val settings = root.getJSONObject("settings")
        assertEquals("RANDOM", settings.getString("reminderMode"))
        assertEquals("dark", settings.getString("themeMode"))
        assertEquals(1320, settings.getInt("windowStartMinute"))
        assertEquals(360, settings.getInt("windowEndMinute"))
        assertEquals(false, settings.getBoolean("showStatusNotification"))
    }

    @Test
    fun `utf8 bom and surrounding whitespace are accepted`() {
        val text = "\uFEFF  " + BackupCodec.encode(sample) + "\n\t"
        assertEquals(sample, BackupCodec.decode(text))
    }

    @Test
    fun `unknown extra fields are ignored`() {
        val root = encoded()
        root.put("futureField", "value")
        root.getJSONArray("answers").getJSONObject(0).put("note", "extra")
        root.getJSONObject("settings").put("futureSetting", 42)
        assertEquals(sample, BackupCodec.decode(root.toString()))
    }

    @Test
    fun `empty or malformed json is rejected`() {
        assertInvalid("   \n", "Файл пустой")
        assertInvalid("{not json", "не удалось прочитать JSON")
        assertInvalid("[1, 2, 3]", "не удалось прочитать JSON")
        assertInvalid("null", "не удалось прочитать JSON")
    }

    @Test
    fun `foreign file is rejected`() {
        val root = encoded().put("format", "something-else")
        assertInvalid(root.toString(), "не резервная копия Clarity")
        assertInvalid(JSONObject().toString(), "не резервная копия Clarity")
    }

    @Test
    fun `unsupported and malformed versions are rejected`() {
        assertInvalid(encoded().put("version", 2).toString(), "не поддерживается")
        assertInvalid(encoded().put("version", "1").toString(), "Повреждено поле «version»")
        assertInvalid(encoded().put("version", 1.5).toString(), "Повреждено поле «version»")
    }

    @Test
    fun `invalid export time is rejected`() {
        assertInvalid(encoded().put("exportedAt", 0).toString(), "exportedAt")
        assertInvalid(encoded().put("exportedAt", -5).toString(), "exportedAt")
        val missing = encoded()
        missing.remove("exportedAt")
        assertInvalid(missing.toString(), "exportedAt")
    }

    @Test
    fun `answers must be a list of valid records`() {
        assertInvalid(encoded().put("answers", "nope").toString(), "answers")
        assertInvalid(encoded().put("answers", listOf("nope")).toString(), "запись ответа №1")
        val extraInvalid = encoded()
        extraInvalid.getJSONArray("answers").put("nope")
        assertInvalid(extraInvalid.toString(), "запись ответа №3")
    }

    @Test
    fun `answer must have id timestamp and boolean sober`() {
        val missingSober = encoded()
        missingSober.getJSONArray("answers").getJSONObject(0).remove("sober")
        assertInvalid(missingSober.toString(), "sober")

        val stringSober = encoded()
        stringSober.getJSONArray("answers").getJSONObject(0).put("sober", "true")
        assertInvalid(stringSober.toString(), "sober")

        val blankId = encoded()
        blankId.getJSONArray("answers").getJSONObject(0).put("id", "  ")
        assertInvalid(blankId.toString(), "идентификатор")

        val zeroTime = encoded()
        zeroTime.getJSONArray("answers").getJSONObject(0).put("timestamp", 0)
        assertInvalid(zeroTime.toString(), "timestamp")

        val futureTime = encoded()
        futureTime.getJSONArray("answers").getJSONObject(0).put("timestamp", 5_000_000_000_000L)
        assertInvalid(futureTime.toString(), "timestamp")

        val fractionalTime = encoded()
        fractionalTime.getJSONArray("answers").getJSONObject(0).put("timestamp", 1_796_999_000_000.5)
        assertInvalid(fractionalTime.toString(), "timestamp")
    }

    @Test
    fun `duplicate answer ids are rejected`() {
        val root = encoded()
        root.getJSONArray("answers").getJSONObject(1).put("id", "later")
        assertInvalid(root.toString(), "повторяется идентификатор")
    }

    @Test
    fun `settings must be present and strictly typed`() {
        val missing = encoded()
        missing.remove("settings")
        assertInvalid(missing.toString(), "settings")
        assertInvalid(encoded().put("settings", "nope").toString(), "settings")

        val bool = encoded()
        bool.getJSONObject("settings").put("remindersEnabled", 1)
        assertInvalid(bool.toString(), "remindersEnabled")

        val mode = encoded()
        mode.getJSONObject("settings").put("reminderMode", "SOMETIMES")
        assertInvalid(mode.toString(), "reminderMode")
    }

    @Test
    fun `schedule values outside supported choices are rejected`() {
        val badInterval = encoded()
        badInterval.getJSONObject("settings").put("intervalMinutes", 45)
        assertInvalid(badInterval.toString(), "intervalMinutes")

        val badMin = encoded()
        badMin.getJSONObject("settings").put("randomMinMinutes", 50)
        assertInvalid(badMin.toString(), "randomMinMinutes")

        val badMax = encoded()
        badMax.getJSONObject("settings").put("randomMaxMinutes", 100)
        assertInvalid(badMax.toString(), "randomMaxMinutes")

        val equalRange = encoded()
        equalRange.getJSONObject("settings")
            .put("randomMinMinutes", 120)
            .put("randomMaxMinutes", 120)
        assertInvalid(equalRange.toString(), "минимум должен быть меньше максимума")
    }

    @Test
    fun `window theme and status settings are validated`() {
        val badWindowStart = encoded()
        badWindowStart.getJSONObject("settings").put("windowStartMinute", -1)
        assertInvalid(badWindowStart.toString(), "активных часов")

        val badWindowEnd = encoded()
        badWindowEnd.getJSONObject("settings").put("windowEndMinute", 1440)
        assertInvalid(badWindowEnd.toString(), "активных часов")

        val badTheme = encoded()
        badTheme.getJSONObject("settings").put("themeMode", "neon")
        assertInvalid(badTheme.toString(), "themeMode")

        val badStatus = encoded()
        badStatus.getJSONObject("settings").put("showStatusNotification", "yes")
        assertInvalid(badStatus.toString(), "showStatusNotification")
    }

    @Test
    fun `all documented fixed intervals and themes decode`() {
        val root = encoded()
        val settings = root.getJSONObject("settings")
        for (interval in listOf(15, 30, 60, 120, 180)) {
            settings.put("intervalMinutes", interval)
            for (theme in ThemeMode.entries) {
                settings.put("themeMode", theme.key)
                settings.put("windowStartMinute", 0)
                settings.put("windowEndMinute", 0)
                val decoded = BackupCodec.decode(root.toString())
                assertEquals(interval, decoded.settings.reminders.intervalMinutes)
                assertEquals(theme, decoded.settings.themeMode)
            }
        }
    }
}
