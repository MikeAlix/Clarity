package com.claritymind.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.claritymind.app.BuildConfig
import com.claritymind.app.MainViewModel
import com.claritymind.app.data.ThemeMode
import com.claritymind.app.domain.ReminderMode
import com.claritymind.app.domain.ReminderOptions
import com.claritymind.app.util.answersCount
import com.claritymind.app.util.capitalizeFirst
import com.claritymind.app.util.clockText
import com.claritymind.app.util.nextTriggerText
import com.claritymind.app.util.windowDescription
import java.time.LocalDate
import java.time.ZoneId

private enum class WindowField { START, END }

private enum class RandomField { MIN, MAX }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainViewModel.UiState,
    modifier: Modifier = Modifier,
    onToggleReminders: (Boolean) -> Unit,
    onModeChange: (ReminderMode) -> Unit,
    onFixedIntervalChange: (Int) -> Unit,
    onRandomMinChange: (Int) -> Unit,
    onRandomMaxChange: (Int) -> Unit,
    onWindowChange: (Int, Int) -> Unit,
    onShowStatusChange: (Boolean) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onClearHistory: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onSendTest: () -> Unit,
    backupBusy: Boolean,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val config = state.settings.reminders

    var showClearDialog by remember { mutableStateOf(false) }
    var editingWindow by remember { mutableStateOf<WindowField?>(null) }
    var editingRandom by remember { mutableStateOf<RandomField?>(null) }

    Box(modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header") {
                ScreenHeader(title = "Настройки", subtitle = "Расписание, тема и данные")
            }

            if (!state.notificationsAllowed) {
                item(key = "permission") {
                    NotificationPermissionCard(
                        onAllow = onRequestPermission,
                        onOpenSettings = onOpenNotificationSettings,
                    )
                }
            }

            item(key = "schedule") {
                ClarityCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Расписание",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (config.enabled) "Вопросы приходят автоматически" else "Автоматические вопросы выключены",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(checked = config.enabled, onCheckedChange = onToggleReminders)
                    }

                    AnimatedVisibility(visible = config.enabled) {
                        Column {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                            Text(
                                text = "Режим",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            ReminderModeSelector(mode = config.mode, onModeChange = onModeChange)
                            Spacer(Modifier.height(16.dp))

                            when (config.mode) {
                                ReminderMode.FIXED -> {
                                    Text(
                                        text = "Спрашивать каждые",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        ReminderOptions.FIXED.forEach { minutes ->
                                            ChoiceChip(
                                                label = ReminderOptions.label(minutes),
                                                selected = config.intervalMinutes == minutes,
                                                onClick = { onFixedIntervalChange(minutes) },
                                            )
                                        }
                                    }
                                }

                                ReminderMode.RANDOM -> {
                                    Text(
                                        text = "Случайный интервал",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        RangeSelector(
                                            label = "От",
                                            value = ReminderOptions.label(config.minIntervalMinutes),
                                            modifier = Modifier.weight(1f),
                                            onClick = { editingRandom = RandomField.MIN },
                                        )
                                        RangeSelector(
                                            label = "До",
                                            value = ReminderOptions.label(config.maxIntervalMinutes),
                                            modifier = Modifier.weight(1f),
                                            onClick = { editingRandom = RandomField.MAX },
                                        )
                                    }
                                    Text(
                                        text = "Вопрос придёт в случайный момент внутри диапазона — так к нему сложнее подготовиться.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "Следующее напоминание",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = capitalizeFirst(nextTriggerText(state.nextTriggerAt, today, zone)),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }

                            TextButton(
                                onClick = onSendTest,
                                enabled = state.notificationsAllowed,
                                contentPadding = PaddingValues(horizontal = 0.dp),
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Отправить вопрос сейчас")
                            }
                            Text(
                                text = if (state.notificationsAllowed) {
                                    "Проверочное уведомление тоже попадёт в историю."
                                } else {
                                    "Сначала разреши уведомления — без них вопрос не появится."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(14.dp))
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = "Статус в шторке",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Тихое уведомление: следующий вопрос, ответы за сегодня и последний ответ.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Switch(
                                    checked = state.settings.showStatusNotification,
                                    onCheckedChange = onShowStatusChange,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "window") {
                ClarityCard {
                    Text(
                        text = "Активные часы",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Вопросы приходят только в этот промежуток времени.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RangeSelector(
                            label = "С",
                            value = clockText(config.windowStartMinute),
                            modifier = Modifier.weight(1f),
                            onClick = { editingWindow = WindowField.START },
                        )
                        RangeSelector(
                            label = "До",
                            value = clockText(config.windowEndMinute),
                            modifier = Modifier.weight(1f),
                            onClick = { editingWindow = WindowField.END },
                        )
                    }
                    Text(
                        text = windowDescription(config.windowStartMinute, config.windowEndMinute),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            item(key = "reliability") {
                ReliabilityCard(onOpenAppSettings = onOpenAppSettings)
            }

            item(key = "appearance") {
                ClarityCard {
                    Text(
                        text = "Оформление",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Тема интерфейса",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            ChoiceChip(
                                label = when (mode) {
                                    ThemeMode.SYSTEM -> "Система"
                                    ThemeMode.LIGHT -> "Светлая"
                                    ThemeMode.DARK -> "Тёмная"
                                },
                                selected = state.settings.themeMode == mode,
                                onClick = { onThemeChange(mode) },
                            )
                        }
                    }
                }
            }

            item(key = "data") {
                ClarityCard {
                    Text(
                        text = "Данные",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${answersCount(state.answers.size)} · хранятся только на этом устройстве",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Резервная копия",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Сохрани историю и настройки в JSON-файл или восстанови их из него.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onExportBackup,
                            enabled = !backupBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Экспорт")
                        }
                        OutlinedButton(
                            onClick = onImportBackup,
                            enabled = !backupBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Импорт")
                        }
                    }
                    Text(
                        text = "Файл не зашифрован: храни его в надёжном месте. При импорте текущие данные заменяются.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                    OutlinedButton(
                        onClick = { showClearDialog = true },
                        enabled = state.answers.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (state.answers.isNotEmpty()) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Очистить историю")
                    }
                }
            }

            item(key = "footer") {
                Text(
                    text = "Clarity · версия ${BuildConfig.VERSION_NAME}\nИстория и настройки остаются на устройстве.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 6.dp),
                )
            }
        }

        editingWindow?.let { field ->
            val initial = if (field == WindowField.START) config.windowStartMinute else config.windowEndMinute
            TimeDialog(
                title = if (field == WindowField.START) "Начало активных часов" else "Конец активных часов",
                initialMinuteOfDay = initial,
                onDismiss = { editingWindow = null },
                onConfirm = { minute ->
                    editingWindow = null
                    if (field == WindowField.START) {
                        onWindowChange(minute, config.windowEndMinute)
                    } else {
                        onWindowChange(config.windowStartMinute, minute)
                    }
                },
            )
        }

        editingRandom?.let { field ->
            val isMin = field == RandomField.MIN
            ChoiceListDialog(
                title = if (isMin) "Минимальный интервал" else "Максимальный интервал",
                options = if (isMin) ReminderOptions.RANDOM_MIN else ReminderOptions.RANDOM_MAX,
                selected = if (isMin) config.minIntervalMinutes else config.maxIntervalMinutes,
                optionLabel = { ReminderOptions.label(it) },
                onSelect = { minutes ->
                    if (isMin) onRandomMinChange(minutes) else onRandomMaxChange(minutes)
                },
                onDismiss = { editingRandom = null },
            )
        }

        if (showClearDialog) {
            ClearHistoryDialog(
                count = state.answers.size,
                onConfirm = {
                    showClearDialog = false
                    onClearHistory()
                },
                onDismiss = { showClearDialog = false },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderModeSelector(
    mode: ReminderMode,
    onModeChange: (ReminderMode) -> Unit,
) {
    val options = listOf(
        ReminderMode.FIXED to "По интервалу",
        ReminderMode.RANDOM to "Случайно",
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = mode == value,
                onClick = { onModeChange(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = { Text(label, maxLines = 1) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

@Composable
private fun RangeSelector(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(
    title: String,
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val pickerState = rememberTimePickerState(
        initialHour = initialMinuteOfDay / 60,
        initialMinute = initialMinuteOfDay % 60,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { TimePicker(state = pickerState) },
        confirmButton = {
            TextButton(onClick = { onConfirm(pickerState.hour * 60 + pickerState.minute) }) {
                Text("Готово")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceListDialog(
    title: String,
    options: List<Int>,
    selected: Int,
    optionLabel: (Int) -> String,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelect(option)
                                onDismiss()
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = optionLabel(option),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть")
            }
        },
    )
}

@Composable
private fun ClearHistoryDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Очистить историю?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                text = "Будут удалены все записи: ${answersCount(count)}. Это действие нельзя отменить.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Очистить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        },
    )
}
