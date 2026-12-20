package com.claritymind.app

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.claritymind.app.data.Answer
import com.claritymind.app.data.AnswerStore
import com.claritymind.app.data.AppSettings
import com.claritymind.app.data.BackupData
import com.claritymind.app.data.BackupFile
import com.claritymind.app.data.SettingsStore
import com.claritymind.app.data.ThemeMode
import com.claritymind.app.domain.HistoryFilter
import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMode
import com.claritymind.app.domain.ReminderOptions
import com.claritymind.app.reminder.NotificationHelper
import com.claritymind.app.reminder.ReminderScheduler
import com.claritymind.app.reminder.StatusNotifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

class MainViewModel(application: Application) : AndroidViewModel(application) {
    data class UiState(
        val answers: List<Answer> = emptyList(),
        val settings: AppSettings = AppSettings(),
        val notificationsAllowed: Boolean = false,
        val nextTriggerAt: Long? = null,
        val historyFilter: HistoryFilter = HistoryFilter.ALL,
        val showOnboarding: Boolean = false,
    )

    private val app = application.applicationContext
    private val store = AnswerStore.get(app)
    private val settingsStore = SettingsStore(app)
    private val prefs = app.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var lastDeleted: Answer? = null

    init {
        refresh()
    }

    /** Reloads everything from the local stores and makes sure the alarm is still armed. */
    fun refresh() {
        val settings = settingsStore.read()
        ReminderScheduler.ensureScheduled(app)
        val next = prefs.getLong(SettingsStore.KEY_NEXT_TRIGGER, 0L)
            .takeIf { it > 0L && settings.reminders.enabled }
        _uiState.update { current ->
            current.copy(
                answers = store.all(),
                settings = settings,
                notificationsAllowed = NotificationHelper.canPostNotifications(app),
                nextTriggerAt = next,
                showOnboarding = !settingsStore.isOnboardingShown(),
            )
        }
    }

    fun recordAnswer(sober: Boolean) {
        store.add(Answer(timestamp = System.currentTimeMillis(), sober = sober))
        NotificationHelper.cancel(app)
        StatusNotifier.update(app)
        _uiState.update { it.copy(answers = store.all()) }
    }

    fun deleteAnswer(id: String) {
        val target = store.all().firstOrNull { it.id == id } ?: return
        if (store.delete(id)) {
            lastDeleted = target
            StatusNotifier.update(app)
            _uiState.update { it.copy(answers = store.all()) }
        }
    }

    fun undoDelete() {
        val answer = lastDeleted ?: return
        lastDeleted = null
        store.add(answer)
        StatusNotifier.update(app)
        _uiState.update { it.copy(answers = store.all()) }
    }

    fun clearHistory() {
        lastDeleted = null
        store.clear()
        StatusNotifier.update(app)
        _uiState.update { it.copy(answers = emptyList()) }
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

    /** Posts the question immediately. The schedule is not changed; the answer is stored normally. */
    fun sendCheckInNow() {
        NotificationHelper.showCheckIn(app)
        _uiState.update { it.copy(notificationsAllowed = NotificationHelper.canPostNotifications(app)) }
    }

    /** Writes the current history and settings to a user-selected document. Runs off the main thread. */
    suspend fun exportBackup(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val backup = BackupData(
                exportedAt = System.currentTimeMillis(),
                answers = store.all(),
                settings = settingsStore.read(),
            )
            BackupFile.write(app, uri, backup)
            Result.success(backup.answers.size)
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
     * Replaces history and settings with an already validated backup and resets the schedule.
     * The in-memory history changes only after answers.json has been written successfully.
     */
    fun restoreBackup(backup: BackupData): Boolean {
        if (!store.replaceAll(backup.answers)) return false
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
            .takeIf { it > 0L && updated.reminders.enabled }
        _uiState.update { it.copy(settings = updated, nextTriggerAt = next) }
    }
}
