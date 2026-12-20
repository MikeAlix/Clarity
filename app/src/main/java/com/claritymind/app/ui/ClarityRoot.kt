package com.claritymind.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.unit.dp
import com.claritymind.app.MainViewModel
import com.claritymind.app.data.BackupData
import com.claritymind.app.data.BackupFile
import com.claritymind.app.data.BackupFormatException
import com.claritymind.app.util.answersCount
import com.claritymind.app.util.backupDateText
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class Tab(val label: String, val icon: ImageVector) {
    TODAY("Сегодня", Icons.Rounded.Home),
    HISTORY("История", Icons.Rounded.DateRange),
    SETTINGS("Настройки", Icons.Rounded.Settings),
}

@Composable
fun ClarityRoot(state: MainViewModel.UiState, viewModel: MainViewModel) {
    val context = LocalContext.current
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
        // Whether granted or not, refresh() picks up the current permission state.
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
                    onSuccess = { count -> showMessage("Резервная копия сохранена: ${answersCount(count)}") },
                    onFailure = {
                        showMessage("Не удалось сохранить файл. Проверь доступ к выбранному месту.")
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
                            when (error) {
                                is BackupFormatException -> error.message ?: "Файл не подходит для импорта."
                                else -> "Не удалось прочитать выбранный файл."
                            },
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
                        // Do not carry a snackbar from one tab over to another.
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
                onAnswer = { sober ->
                    viewModel.recordAnswer(sober)
                    showMessage(if (sober) "Записано: трезв" else "Записано: выпил")
                },
                onRequestPermission = requestPermission,
                onOpenNotificationSettings = openNotificationSettings,
                onOpenSettings = { tab = Tab.SETTINGS },
                onOpenHistory = { tab = Tab.HISTORY },
            )

            Tab.HISTORY -> HistoryScreen(
                state = state,
                modifier = screenModifier,
                onFilterChange = viewModel::setFilter,
                onDelete = { id ->
                    viewModel.deleteAnswer(id)
                    showMessage(
                        message = "Ответ удалён",
                        actionLabel = "Отменить",
                        duration = SnackbarDuration.Long,
                        onAction = { viewModel.undoDelete() },
                    )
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
                onClearHistory = {
                    viewModel.clearHistory()
                    showMessage("История очищена")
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
        val sober = backup.answers.count { it.sober }
        val drank = backup.answers.size - sober
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Импортировать резервную копию?") },
            text = {
                Column {
                    Text("В файле: ${answersCount(backup.answers.size)} (трезв — $sober, выпил — $drank).")
                    Text(
                        text = "Копия создана: ${backupDateText(backup.exportedAt)}.",
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        text = "Текущие история и настройки будут заменены. После подтверждения отменить импорт нельзя.",
                        modifier = Modifier.padding(top = 12.dp),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImport = null
                        if (viewModel.restoreBackup(backup)) {
                            showMessage("Импортировано: ${answersCount(backup.answers.size)}")
                        } else {
                            showMessage("Не удалось сохранить импортированные данные.")
                        }
                    },
                ) {
                    Text("Импортировать")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) {
                    Text("Отмена")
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
                NavigationBarItem(
                    selected = current == tab,
                    onClick = { onSelect(tab) },
                    icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                    label = { Text(tab.label) },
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
            // Nothing else we can do; the system settings screen is unavailable.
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
        // System settings are unavailable; the hints in the dialog/card still explain what to do.
    }
}
