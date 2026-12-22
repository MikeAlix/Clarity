package com.claritymind.app

import android.annotation.SuppressLint
import android.app.Application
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
        val nextTriggers: Map<String, Long> = emptyMap(),
        val historyFilter: HistoryFilter = HistoryFilter.ALL,
        val showOnboarding: Boolean = false,
    )

    private val app = application.applicationContext
    private val store = TrackerStore.get(app)
    private val settingsStore = SettingsStore(app)
    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var lastDeleted: CheckIn? = null

    init {
        refresh()
    }

    /** Reloads local data and makes sure every enabled habit has its own alarm. */
    fun refresh() {
        val settings = settingsStore.read()
        NotificationHelper.cancelLegacy(app)
        ReminderScheduler.ensureScheduled(app)
        val snapshot = store.snapshot()
        val next = ReminderScheduler.nextTriggers(app)
        _uiState.update { current ->
            current.copy(
                habits = snapshot.habits,
                checkIns = snapshot.checkIns,
                settings = settings,
                notificationsAllowed = NotificationHelper.canPostNotifications(app),
                nextTriggers = next,
                showOnboarding = !settingsStore.isOnboardingShown(),
            )
        }
    }

    fun addHabit(name: String, question: String, schedule: ReminderConfig): Boolean {
        val habit = Habit(
            name = name.trim(),
            question = question.trim(),
            createdAt = System.currentTimeMillis(),
            schedule = schedule,
        )
        if (!store.addHabit(habit)) return false
        ReminderScheduler.scheduleFresh(app, habit.id)
        updateLocalState()
        return true
    }

    fun updateHabit(id: String, name: String, question: String, schedule: ReminderConfig): Boolean {
        val current = store.habits().firstOrNull { it.id == id } ?: return false
        val updated = current.copy(name = name.trim(), question = question.trim(), schedule = schedule)
        if (!store.updateHabit(updated)) return false
        // The pending question may show the old wording or belong to the old schedule.
        NotificationHelper.cancel(app, id)
        if (current.schedule != schedule) {
            ReminderScheduler.scheduleFresh(app, id)
        } else {
            StatusNotifier.update(app)
        }
        updateLocalState()
        return true
    }

    fun deleteHabit(id: String): Boolean {
        if (!store.deleteHabit(id)) return false
        lastDeleted = null
        ReminderScheduler.cancelHabit(app, id)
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
        NotificationHelper.cancel(app, habitId)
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

    /** Writes habits, their schedules, check-ins and settings to a user-selected document. */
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
     * Replaces habits, history and settings with a validated backup and resets every habit timer.
     * In-memory data changes only after tracker.json has been written successfully.
     */
    fun restoreBackup(backup: BackupData): Boolean {
        if (!store.replaceAll(backup.habits, backup.checkIns)) return false
        settingsStore.write(backup.settings)
        lastDeleted = null
        NotificationHelper.cancelLegacy(app)
        ReminderScheduler.cancelAll(app)
        ReminderScheduler.ensureScheduled(app)
        refresh()
        NotificationHelper.notifyDataChanged(app)
        return true
    }

    private fun updateLocalState() {
        val snapshot = store.snapshot()
        val settings = settingsStore.read()
        _uiState.update {
            it.copy(
                habits = snapshot.habits,
                checkIns = snapshot.checkIns,
                settings = settings,
                notificationsAllowed = NotificationHelper.canPostNotifications(app),
                nextTriggers = ReminderScheduler.nextTriggers(app),
            )
        }
    }
}
