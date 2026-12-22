package com.claritymind.app

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.claritymind.app.data.AppLanguage
import com.claritymind.app.data.AppSettings
import com.claritymind.app.data.BackupData
import com.claritymind.app.data.BackupFile
import com.claritymind.app.data.CheckIn
import com.claritymind.app.data.Habit
import com.claritymind.app.data.SettingsStore
import com.claritymind.app.data.ThemeMode
import com.claritymind.app.data.TrackerStore
import com.claritymind.app.domain.HistoryFilter
import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMode
import com.claritymind.app.domain.ReminderOptions
import com.claritymind.app.reminder.CheckInPrompter
import com.claritymind.app.reminder.NotificationHelper
import com.claritymind.app.reminder.ReminderScheduler
import com.claritymind.app.reminder.StatusNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

@SuppressLint("StaticFieldLeak") // ViewModel only keeps the application context, never an Activity.
class MainViewModel(application: Application) : AndroidViewModel(application) {
    data class UiState(
        val habits: List<Habit> = emptyList(),
        val checkIns: List<CheckIn> = emptyList(),
        val settings: AppSettings = AppSettings(),
        val notificationsAllowed: Boolean = false,
        val nextTriggerAt: Long? = null,
        val historyFilter: HistoryFilter = HistoryFilter.ALL,
        val showOnboarding: Boolean = false,
    )

    private val app = application.applicationContext
    private val store = TrackerStore.get(app)
    private val settingsStore = SettingsStore(app)
    private val prefs = app.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var lastDeleted: CheckIn? = null

    init {
        refresh()
    }

    /** Reloads local data and makes sure the alarm reflects the current habits and settings. */
    fun refresh() {
        val settings = settingsStore.read()
        ReminderScheduler.ensureScheduled(app)
        val snapshot = store.snapshot()
        val next = prefs.getLong(SettingsStore.KEY_NEXT_TRIGGER, 0L)
            .takeIf { it > 0L && settings.reminders.enabled && snapshot.habits.isNotEmpty() }
        _uiState.update { current ->
            current.copy(
                habits = snapshot.habits,
                checkIns = snapshot.checkIns,
                settings = settings,
                notificationsAllowed = NotificationHelper.canPostNotifications(app),
                nextTriggerAt = next,
                showOnboarding = !settingsStore.isOnboardingShown(),
            )
        }
    }

    fun addHabit(name: String, question: String): Boolean {
        val wasEmpty = store.habits().isEmpty()
        val habit = Habit(
            name = name.trim(),
            question = question.trim(),
            createdAt = System.currentTimeMillis(),
        )
        if (!store.addHabit(habit)) return false
        if (wasEmpty) {
            ReminderScheduler.scheduleFresh(app)
        } else {
            StatusNotifier.update(app)
        }
        updateLocalState()
        return true
    }

    fun updateHabit(id: String, name: String, question: String): Boolean {
        val current = store.habits().firstOrNull { it.id == id } ?: return false
        val updated = current.copy(name = name.trim(), question = question.trim())
        if (!store.updateHabit(updated)) return false
        if (prefs.getString(SettingsStore.KEY_LAST_PROMPTED_HABIT, null) == id) {
            NotificationHelper.cancel(app)
        }
        StatusNotifier.update(app)
        updateLocalState()
        return true
    }

    fun deleteHabit(id: String): Boolean {
        val before = store.habits()
        val lastPrompted = prefs.getString(SettingsStore.KEY_LAST_PROMPTED_HABIT, null)
        if (lastPrompted == id) {
            val index = before.indexOfFirst { it.id == id }
            if (before.size > 1 && index >= 0) {
                val previous = before[(index - 1 + before.size) % before.size]
                prefs.edit().putString(SettingsStore.KEY_LAST_PROMPTED_HABIT, previous.id).apply()
            } else {
                prefs.edit().remove(SettingsStore.KEY_LAST_PROMPTED_HABIT).apply()
            }
        }
        if (!store.deleteHabit(id)) return false
        lastDeleted = null
        NotificationHelper.cancel(app)
        if (store.habits().isEmpty()) {
            ReminderScheduler.cancel(app)
        } else {
            StatusNotifier.update(app)
        }
        updateLocalState()
        return true
    }

    fun recordAnswer(habitId: String, yes: Boolean) {
        val saved = store.addCheckIn(
            CheckIn(
                habitId = habitId,
                timestamp = System.currentTimeMillis(),
                yes = yes,
            ),
        )
        if (!saved) return
        if (prefs.getString(SettingsStore.KEY_LAST_PROMPTED_HABIT, null) == habitId) {
            NotificationHelper.cancel(app)
        }
        StatusNotifier.update(app)
        updateLocalState()
    }

    fun deleteCheckIn(id: String): Boolean {
        val target = store.checkIns().firstOrNull { it.id == id } ?: return false
        if (!store.deleteCheckIn(id)) return false
        lastDeleted = target
        StatusNotifier.update(app)
        updateLocalState()
        return true
    }

    fun undoDelete() {
        val entry = lastDeleted ?: return
        lastDeleted = null
        if (store.addCheckIn(entry)) {
            StatusNotifier.update(app)
            updateLocalState()
        }
    }

    fun clearHistory() {
        lastDeleted = null
        if (store.clearCheckIns()) {
            StatusNotifier.update(app)
            updateLocalState()
        }
    }

    fun setFilter(filter: HistoryFilter) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun setRemindersEnabled(enabled: Boolean) = updateReminderConfig { it.copy(enabled = enabled) }

    fun setMode(mode: ReminderMode) = updateReminderConfig { it.copy(mode = mode) }

    fun setFixedInterval(minutes: Int) =
        updateReminderConfig { it.copy(intervalMinutes = ReminderOptions.fixedOrDefault(minutes)) }

    fun setRandomMin(minutes: Int) = updateReminderConfig { config ->
        val low = minutes.coerceIn(15, 180)
        var high = config.maxIntervalMinutes
        if (high <= low) {
            high = ReminderOptions.RANDOM_MAX.firstOrNull { it > low } ?: 240
        }
        config.copy(minIntervalMinutes = low, maxIntervalMinutes = high)
    }

    fun setRandomMax(minutes: Int) = updateReminderConfig { config ->
        val high = minutes.coerceIn(30, 240)
        var low = config.minIntervalMinutes
        if (low >= high) {
            low = ReminderOptions.RANDOM_MIN.lastOrNull { it < high } ?: 15
        }
        config.copy(minIntervalMinutes = low, maxIntervalMinutes = high)
    }

    fun setWindow(startMinute: Int, endMinute: Int) = updateReminderConfig {
        it.copy(
            windowStartMinute = startMinute.coerceIn(0, 1439),
            windowEndMinute = endMinute.coerceIn(0, 1439),
        )
    }

    fun setThemeMode(mode: ThemeMode) {
        val current = settingsStore.read()
        val updated = current.copy(themeMode = mode)
        settingsStore.write(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun setLanguage(language: AppLanguage) {
        val current = settingsStore.read()
        val updated = current.copy(language = language)
        settingsStore.write(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun setShowStatus(enabled: Boolean) {
        val current = settingsStore.read()
        val updated = current.copy(showStatusNotification = enabled)
        settingsStore.write(updated)
        StatusNotifier.update(app)
        _uiState.update { it.copy(settings = updated) }
    }

    fun dismissOnboarding() {
        settingsStore.markOnboardingShown()
        _uiState.update { it.copy(showOnboarding = false) }
    }

    /** Posts the next habit question immediately. The schedule itself is not changed. */
    fun sendCheckInNow() {
        CheckInPrompter.promptNext(app)
        _uiState.update { it.copy(notificationsAllowed = NotificationHelper.canPostNotifications(app)) }
    }

    /** Writes the current habits, check-ins and settings to a user-selected document. */
    suspend fun exportBackup(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val snapshot = store.snapshot()
            val backup = BackupData(
                exportedAt = System.currentTimeMillis(),
                habits = snapshot.habits,
                checkIns = snapshot.checkIns,
                settings = settingsStore.read(),
            )
            BackupFile.write(app, uri, backup)
            Result.success(backup.checkIns.size)
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    /** Reads and validates a backup without changing any app data yet. Runs off the main thread. */
    suspend fun readBackup(uri: Uri): Result<BackupData> = withContext(Dispatchers.IO) {
        try {
            Result.success(BackupFile.read(app, uri))
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    /**
     * Replaces habits, history and settings with an already validated backup and resets the
     * schedule. In-memory data changes only after tracker.json has been written successfully.
     */
    fun restoreBackup(backup: BackupData): Boolean {
        if (!store.replaceAll(backup.habits, backup.checkIns)) return false
        settingsStore.write(backup.settings)
        lastDeleted = null
        NotificationHelper.cancel(app)
        ReminderScheduler.scheduleFresh(app)
        refresh()
        NotificationHelper.notifyDataChanged(app)
        return true
    }

    private fun updateReminderConfig(transform: (ReminderConfig) -> ReminderConfig) {
        val current = settingsStore.read()
        val updated = current.copy(reminders = transform(current.reminders))
        settingsStore.write(updated)
        ReminderScheduler.scheduleFresh(app)
        val next = prefs.getLong(SettingsStore.KEY_NEXT_TRIGGER, 0L)
            .takeIf { it > 0L && updated.reminders.enabled && store.habits().isNotEmpty() }
        _uiState.update { it.copy(settings = updated, nextTriggerAt = next) }
    }

    private fun updateLocalState() {
        val snapshot = store.snapshot()
        val settings = settingsStore.read()
        val next = prefs.getLong(SettingsStore.KEY_NEXT_TRIGGER, 0L)
            .takeIf { it > 0L && settings.reminders.enabled && snapshot.habits.isNotEmpty() }
        _uiState.update {
            it.copy(
                habits = snapshot.habits,
                checkIns = snapshot.checkIns,
                settings = settings,
                nextTriggerAt = next,
                notificationsAllowed = NotificationHelper.canPostNotifications(app),
            )
        }
    }
}
