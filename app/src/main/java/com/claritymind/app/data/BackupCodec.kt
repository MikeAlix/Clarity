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
    val answers: List<Answer>,
    val settings: AppSettings,
)

class BackupFormatException(message: String) : Exception(message)

/**
 * Reads and writes Clarity's portable backup format. Kept independent from Android's
 * ContentResolver so the format and its validation can be unit-tested on the JVM.
 */
object BackupCodec {
    const val FORMAT = "clarity-backup"
    const val VERSION = 1

    private const val MAX_ANSWER_COUNT = 100_000
    private const val MAX_ID_LENGTH = 128
    private const val MAX_TIMESTAMP = 4_102_444_800_000L // 2100-01-01T00:00:00Z

    fun encode(data: BackupData): String {
        val answers = JSONArray()
        data.answers.forEach { answer ->
            answers.put(
                JSONObject()
                    .put("id", answer.id)
                    .put("timestamp", answer.timestamp)
                    .put("sober", answer.sober),
            )
        }

        val config = data.settings.reminders
        val settings = JSONObject()
            .put("remindersEnabled", config.enabled)
            .put("reminderMode", config.mode.name)
            .put("intervalMinutes", config.intervalMinutes)
            .put("randomMinMinutes", config.minIntervalMinutes)
            .put("randomMaxMinutes", config.maxIntervalMinutes)
            .put("windowStartMinute", config.windowStartMinute)
            .put("windowEndMinute", config.windowEndMinute)
            .put("themeMode", data.settings.themeMode.key)
            .put("showStatusNotification", data.settings.showStatusNotification)

        val root = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", data.exportedAt)
            .put("answers", answers)
            .put("settings", settings)
        return root.toString(2) + "\n"
    }

    fun decode(raw: String): BackupData {
        val text = raw.removePrefix("\uFEFF").trim()
        if (text.isEmpty()) fail("Файл пустой.")

        val root = try {
            JSONObject(text)
        } catch (_: JSONException) {
            fail("Файл повреждён: не удалось прочитать JSON.")
        }

        if (root.opt("format") != FORMAT) fail("Это не резервная копия Clarity.")
        val version = numberField(root, "version", "version")
        if (version != VERSION.toLong()) {
            fail("Версия резервной копии не поддерживается. Эта версия приложения читает копии версии $VERSION.")
        }

        val exportedAt = numberField(root, "exportedAt", "exportedAt", min = 1L, max = MAX_TIMESTAMP)
        val answers = decodeAnswers(root.opt("answers"))
        val settings = decodeSettings(root.opt("settings"))
        return BackupData(exportedAt = exportedAt, answers = answers, settings = settings)
    }

    private fun decodeAnswers(value: Any?): List<Answer> {
        val array = value as? JSONArray ?: fail("Повреждено поле «answers»: ожидается список ответов.")
        if (array.length() > MAX_ANSWER_COUNT) {
            fail("В резервной копии слишком много ответов.")
        }

        val seenIds = HashSet<String>(array.length())
        val answers = ArrayList<Answer>(array.length())
        for (index in 0 until array.length()) {
            val item = array.opt(index) as? JSONObject
                ?: fail("Повреждена запись ответа №${index + 1}.")
            val id = item.opt("id") as? String
                ?: fail("Повреждён идентификатор ответа №${index + 1}.")
            if (id.isBlank() || id.length > MAX_ID_LENGTH) {
                fail("Повреждён идентификатор ответа №${index + 1}.")
            }
            if (!seenIds.add(id)) {
                fail("В файле повторяется идентификатор ответа «$id».")
            }
            val timestamp = numberField(
                item,
                "timestamp",
                "ответ №${index + 1}.timestamp",
                min = 1L,
                max = MAX_TIMESTAMP,
            )
            val sober = item.opt("sober") as? Boolean
                ?: fail("Повреждено поле «sober» в ответе №${index + 1}.")
            answers.add(Answer(id = id, timestamp = timestamp, sober = sober))
        }
        return answers
    }

    private fun decodeSettings(value: Any?): AppSettings {
        val json = value as? JSONObject ?: fail("Повреждено поле «settings»: ожидаются настройки.")

        val enabled = booleanField(json, "remindersEnabled")
        val modeName = stringField(json, "reminderMode")
        val mode = when (modeName) {
            ReminderMode.FIXED.name -> ReminderMode.FIXED
            ReminderMode.RANDOM.name -> ReminderMode.RANDOM
            else -> fail("Недопустимое значение поля «settings.reminderMode».")
        }
        val interval = intField(json, "intervalMinutes", "settings.intervalMinutes")
        if (interval !in ReminderOptions.FIXED) {
            fail("Недопустимое значение поля «settings.intervalMinutes».")
        }
        val randomMin = intField(json, "randomMinMinutes", "settings.randomMinMinutes")
        if (randomMin !in ReminderOptions.RANDOM_MIN) {
            fail("Недопустимое значение поля «settings.randomMinMinutes».")
        }
        val randomMax = intField(json, "randomMaxMinutes", "settings.randomMaxMinutes")
        if (randomMax !in ReminderOptions.RANDOM_MAX) {
            fail("Недопустимое значение поля «settings.randomMaxMinutes».")
        }
        if (randomMin >= randomMax) {
            fail("Повреждены случайные интервалы: минимум должен быть меньше максимума.")
        }
        val windowStart = intField(json, "windowStartMinute", "settings.windowStartMinute")
        val windowEnd = intField(json, "windowEndMinute", "settings.windowEndMinute")
        if (windowStart !in 0..1439 || windowEnd !in 0..1439) {
            fail("Время активных часов должно быть в пределах суток.")
        }
        val themeName = stringField(json, "themeMode")
        val theme = ThemeMode.entries.firstOrNull { it.key == themeName }
            ?: fail("Недопустимое значение поля «settings.themeMode».")
        val showStatus = booleanField(json, "showStatusNotification")

        return AppSettings(
            reminders = ReminderConfig(
                enabled = enabled,
                mode = mode,
                intervalMinutes = interval,
                minIntervalMinutes = randomMin,
                maxIntervalMinutes = randomMax,
                windowStartMinute = windowStart,
                windowEndMinute = windowEnd,
            ),
            themeMode = theme,
            showStatusNotification = showStatus,
        )
    }

    private fun numberField(
        json: JSONObject,
        key: String,
        label: String,
        min: Long = Long.MIN_VALUE,
        max: Long = Long.MAX_VALUE,
    ): Long {
        val value = json.opt(key) as? Number ?: fail("Повреждено поле «$label».")
        val asDouble = value.toDouble()
        if (!asDouble.isFinite() || asDouble % 1.0 != 0.0) {
            fail("Повреждено поле «$label».")
        }
        val asLong = value.toLong()
        if (asLong < min || asLong > max) fail("Недопустимое значение поля «$label».")
        return asLong
    }

    private fun intField(json: JSONObject, key: String, label: String): Int =
        numberField(json, key, label, min = Int.MIN_VALUE.toLong(), max = Int.MAX_VALUE.toLong()).toInt()

    private fun booleanField(json: JSONObject, key: String): Boolean =
        json.opt(key) as? Boolean ?: fail("Повреждено поле «settings.$key».")

    private fun stringField(json: JSONObject, key: String): String =
        json.opt(key) as? String ?: fail("Повреждено поле «settings.$key».")

    private fun fail(message: String): Nothing = throw BackupFormatException(message)
}
