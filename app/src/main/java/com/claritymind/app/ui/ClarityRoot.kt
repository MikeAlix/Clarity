package com.claritymind.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.claritymind.app.MainViewModel
import com.claritymind.app.R
import com.claritymind.app.data.BackupData
import com.claritymind.app.data.BackupError
import com.claritymind.app.data.BackupFile
import com.claritymind.app.data.BackupFormatException
import com.claritymind.app.util.backupDateText
import com.claritymind.app.util.checkInsCount
import com.claritymind.app.util.habitsCount
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class Tab(@StringRes val labelRes: Int, val icon: ImageVector) {
    TODAY(R.string.tab_today, Icons.Rounded.Home),
    HISTORY(R.string.tab_history, Icons.Rounded.DateRange),
    SETTINGS(R.string.tab_settings, Icons.Rounded.Settings),
}

@Composable
fun ClarityRoot(state: MainViewModel.UiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    val activity = context.findActivity()
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var backupBusy by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<BackupData?>(null) }

    fun showMessage(
        message: String,
        actionLabel: String? = null,
        duration: SnackbarDuration = SnackbarDuration.Short,
        onAction: (() -> Unit)? = null,
    ) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = duration,
                withDismissAction = false,
            )
            if (result == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refresh()
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupFile.MIME_TYPE),
    ) { uri ->
        if (uri != null) {
            backupBusy = true
            scope.launch {
                val result = viewModel.exportBackup(uri)
                backupBusy = false
                result.fold(
                    onSuccess = { count ->
                        showMessage(
                            context.getString(
                                R.string.backup_exported,
                                checkInsCount(context, count),
                            ),
                        )
                    },
                    onFailure = {
                        showMessage(context.getString(R.string.backup_export_failed))
                    },
                )
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            backupBusy = true
            scope.launch {
                val result = viewModel.readBackup(uri)
                backupBusy = false
                result.fold(
                    onSuccess = { pendingImport = it },
                    onFailure = { error ->
                        showMessage(
                            message = backupErrorMessage(context, error),
                            duration = SnackbarDuration.Long,
                        )
                    },
                )
            }
        }
    }

    val requestPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openAppNotificationSettings(context)
        }
    }

    val openNotificationSettings: () -> Unit = { openAppNotificationSettings(context) }
    val openAppSettings: () -> Unit = { openAppDetailsSettings(context) }

    BackHandler(enabled = tab != Tab.TODAY) {
        tab = Tab.TODAY
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        },
        bottomBar = {
            ClarityBottomBar(
                current = tab,
                onSelect = { next ->
                    if (next != tab) {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        tab = next
                    }
                },
            )
        },
    ) { innerPadding ->
        val screenModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        when (tab) {
            Tab.TODAY -> TodayScreen(
                state = state,
                modifier = screenModifier,
                onAnswer = { habitId, yes ->
                    viewModel.recordAnswer(habitId, yes)
                    showMessage(
                        context.getString(
                            if (yes) R.string.answer_recorded_yes else R.string.answer_recorded_no,
                        ),
                    )
                },
                onAddHabit = { name, question -> viewModel.addHabit(name, question) },
                onUpdateHabit = { id, name, question -> viewModel.updateHabit(id, name, question) },
                onDeleteHabit = { id ->
                    if (viewModel.deleteHabit(id)) {
                        showMessage(context.getString(R.string.habit_deleted))
                    }
                },
                onRequestPermission = requestPermission,
                onOpenNotificationSettings = openNotificationSettings,
                onOpenSettings = { tab = Tab.SETTINGS },
            )

            Tab.HISTORY -> HistoryScreen(
                state = state,
                modifier = screenModifier,
                onFilterChange = viewModel::setFilter,
                onDelete = { id ->
                    if (viewModel.deleteCheckIn(id)) {
                        showMessage(
                            message = context.getString(R.string.checkin_deleted),
                            actionLabel = context.getString(R.string.action_undo),
                            duration = SnackbarDuration.Long,
                            onAction = { viewModel.undoDelete() },
                        )
                    }
                },
            )

            Tab.SETTINGS -> SettingsScreen(
                state = state,
                modifier = screenModifier,
                onToggleReminders = viewModel::setRemindersEnabled,
                onModeChange = viewModel::setMode,
                onFixedIntervalChange = viewModel::setFixedInterval,
                onRandomMinChange = viewModel::setRandomMin,
                onRandomMaxChange = viewModel::setRandomMax,
                onWindowChange = viewModel::setWindow,
                onShowStatusChange = viewModel::setShowStatus,
                onThemeChange = viewModel::setThemeMode,
                onLanguageChange = { language ->
                    if (language != state.settings.language) {
                        viewModel.setLanguage(language)
                        activity?.recreate()
                    }
                },
                onClearHistory = {
                    viewModel.clearHistory()
                    showMessage(context.getString(R.string.history_cleared))
                },
                onRequestPermission = requestPermission,
                onOpenNotificationSettings = openNotificationSettings,
                onOpenAppSettings = openAppSettings,
                onSendTest = { viewModel.sendCheckInNow() },
                backupBusy = backupBusy,
                onExportBackup = {
                    exportBackupLauncher.launch("clarity-backup-${LocalDate.now()}.json")
                },
                onImportBackup = { importBackupLauncher.launch(arrayOf("*/*")) },
            )
        }
    }

    pendingImport?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.backup_import_title)) },
            text = {
                Column {
                    Text(
                        stringResource(
                            R.string.backup_import_summary,
                            habitsCount(context, backup.habits.size),
                            checkInsCount(context, backup.checkIns.size),
                        ),
                    )
                    Text(
                        text = stringResource(
                            R.string.backup_created_at,
                            backupDateText(context, backup.exportedAt),
                        ),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        text = stringResource(R.string.backup_import_warning),
                        modifier = Modifier.padding(top = 12.dp),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImport = null
                        val languageChanged = backup.settings.language != state.settings.language
                        if (viewModel.restoreBackup(backup)) {
                            if (languageChanged) {
                                activity?.recreate()
                            } else {
                                showMessage(context.getString(R.string.backup_imported))
                            }
                        } else {
                            showMessage(context.getString(R.string.backup_import_failed))
                        }
                    },
                ) {
                    Text(stringResource(R.string.backup_import_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (state.showOnboarding) {
        ReliabilityOnboardingDialog(
            onDismiss = { viewModel.dismissOnboarding() },
            onOpenAppSettings = {
                viewModel.dismissOnboarding()
                openAppDetailsSettings(context)
            },
        )
    }
}

@Composable
private fun ClarityBottomBar(current: Tab, onSelect: (Tab) -> Unit) {
    Column {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            Tab.entries.forEach { tab ->
                val label = stringResource(tab.labelRes)
                NavigationBarItem(
                    selected = current == tab,
                    onClick = { onSelect(tab) },
                    icon = { Icon(imageVector = tab.icon, contentDescription = label) },
                    label = { Text(label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

private fun backupErrorMessage(context: Context, error: Throwable): String =
    when (error) {
        is BackupFormatException -> context.getString(
            when (error.error) {
                BackupError.EMPTY -> R.string.backup_error_empty
                BackupError.INVALID_JSON -> R.string.backup_error_invalid_json
                BackupError.NOT_BACKUP -> R.string.backup_error_not_backup
                BackupError.LEGACY_VERSION -> R.string.backup_error_legacy_version
                BackupError.UNSUPPORTED_VERSION -> R.string.backup_error_version
                BackupError.INVALID_DATA -> R.string.backup_error_invalid_data
                BackupError.TOO_LARGE -> R.string.backup_error_too_large
            },
        )
        else -> context.getString(R.string.backup_read_failed)
    }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun openAppNotificationSettings(context: Context) {
    val app = context.applicationContext
    val notificationSettings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        app.startActivity(notificationSettings)
    } catch (_: Exception) {
        try {
            app.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", app.packageName, null),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: Exception) {
            // System settings are unavailable.
        }
    }
}

private fun openAppDetailsSettings(context: Context) {
    val app = context.applicationContext
    try {
        app.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", app.packageName, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: Exception) {
        // System settings are unavailable.
    }
}
