package com.claritymind.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.claritymind.app.R
import com.claritymind.app.domain.ReminderConfig
import com.claritymind.app.domain.ReminderMode
import com.claritymind.app.domain.ReminderOptions
import com.claritymind.app.util.clockText
import com.claritymind.app.util.intervalLabel

val ReminderConfigSaver: Saver<ReminderConfig, Any> = listSaver(
    save = {
        listOf(
            it.enabled,
            it.mode.name,
            it.intervalMinutes,
            it.minIntervalMinutes,
            it.maxIntervalMinutes,
            it.windowStartMinute,
            it.windowEndMinute,
            it.dailyMinute,
        )
    },
    restore = {
        ReminderConfig(
            enabled = it[0] as Boolean,
            mode = ReminderMode.valueOf(it[1] as String),
            intervalMinutes = it[2] as Int,
            minIntervalMinutes = it[3] as Int,
            maxIntervalMinutes = it[4] as Int,
            windowStartMinute = it[5] as Int,
            windowEndMinute = it[6] as Int,
            dailyMinute = it[7] as Int,
        )
    },
)

private enum class ScheduleTimeField { DAILY, WINDOW_START, WINDOW_END }

private enum class ScheduleRandomField { MIN, MAX }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HabitScheduleEditor(
    schedule: ReminderConfig,
    onScheduleChange: (ReminderConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var editingTime by remember { mutableStateOf<ScheduleTimeField?>(null) }
    var editingRandom by remember { mutableStateOf<ScheduleRandomField?>(null) }

    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.schedule_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.schedule_enabled_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = schedule.enabled,
                onCheckedChange = { onScheduleChange(schedule.copy(enabled = it)) },
            )
        }

        AnimatedVisibility(visible = schedule.enabled) {
            Column {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ScheduleModeChip(
                        label = stringResource(R.string.schedule_mode_daily),
                        selected = schedule.mode == ReminderMode.DAILY,
                        onClick = { onScheduleChange(schedule.copy(mode = ReminderMode.DAILY)) },
                    )
                    ScheduleModeChip(
                        label = stringResource(R.string.mode_fixed),
                        selected = schedule.mode == ReminderMode.FIXED,
                        onClick = { onScheduleChange(schedule.copy(mode = ReminderMode.FIXED)) },
                    )
                    ScheduleModeChip(
                        label = stringResource(R.string.mode_random),
                        selected = schedule.mode == ReminderMode.RANDOM,
                        onClick = { onScheduleChange(schedule.copy(mode = ReminderMode.RANDOM)) },
                    )
                }
                Spacer(Modifier.height(12.dp))

                when (schedule.mode) {
                    ReminderMode.DAILY -> {
                        ScheduleRangeSelector(
                            label = stringResource(R.string.schedule_time_label),
                            value = clockText(schedule.dailyMinute),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { editingTime = ScheduleTimeField.DAILY },
                        )
                    }

                    ReminderMode.FIXED -> {
                        Text(
                            text = stringResource(R.string.ask_every),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ReminderOptions.FIXED.forEach { minutes ->
                                ScheduleModeChip(
                                    label = intervalLabel(context, minutes),
                                    selected = schedule.intervalMinutes == minutes,
                                    onClick = { onScheduleChange(schedule.copy(intervalMinutes = minutes)) },
                                )
                            }
                        }
                        ActiveWindowEditor(schedule, onScheduleChange, onPickTime = { editingTime = it })
                    }

                    ReminderMode.RANDOM -> {
                        Text(
                            text = stringResource(R.string.random_interval),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ScheduleRangeSelector(
                                label = stringResource(R.string.random_from),
                                value = intervalLabel(context, schedule.minIntervalMinutes),
                                modifier = Modifier.weight(1f),
                                onClick = { editingRandom = ScheduleRandomField.MIN },
                            )
                            ScheduleRangeSelector(
                                label = stringResource(R.string.random_to),
                                value = intervalLabel(context, schedule.maxIntervalMinutes),
                                modifier = Modifier.weight(1f),
                                onClick = { editingRandom = ScheduleRandomField.MAX },
                            )
                        }
                        Text(
                            text = stringResource(R.string.random_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        ActiveWindowEditor(schedule, onScheduleChange, onPickTime = { editingTime = it })
                    }
                }
            }
        }
    }

    editingTime?.let { field ->
        val initial = when (field) {
            ScheduleTimeField.DAILY -> schedule.dailyMinute
            ScheduleTimeField.WINDOW_START -> schedule.windowStartMinute
            ScheduleTimeField.WINDOW_END -> schedule.windowEndMinute
        }
        val title = stringResource(
            when (field) {
                ScheduleTimeField.DAILY -> R.string.schedule_time_title
                ScheduleTimeField.WINDOW_START -> R.string.active_start_title
                ScheduleTimeField.WINDOW_END -> R.string.active_end_title
            },
        )
        TimePickerDialog(
            title = title,
            initialMinuteOfDay = initial,
            onDismiss = { editingTime = null },
            onConfirm = { minute ->
                editingTime = null
                onScheduleChange(
                    when (field) {
                        ScheduleTimeField.DAILY -> schedule.copy(dailyMinute = minute)
                        ScheduleTimeField.WINDOW_START -> schedule.copy(windowStartMinute = minute)
                        ScheduleTimeField.WINDOW_END -> schedule.copy(windowEndMinute = minute)
                    },
                )
            },
        )
    }

    editingRandom?.let { field ->
        val isMin = field == ScheduleRandomField.MIN
        ChoiceListDialog(
            title = stringResource(if (isMin) R.string.random_min_title else R.string.random_max_title),
            options = if (isMin) ReminderOptions.RANDOM_MIN else ReminderOptions.RANDOM_MAX,
            selected = if (isMin) schedule.minIntervalMinutes else schedule.maxIntervalMinutes,
            optionLabel = { intervalLabel(context, it) },
            onSelect = { minutes ->
                if (isMin) {
                    val high = if (schedule.maxIntervalMinutes <= minutes) {
                        ReminderOptions.RANDOM_MAX.firstOrNull { it > minutes } ?: 240
                    } else {
                        schedule.maxIntervalMinutes
                    }
                    onScheduleChange(schedule.copy(minIntervalMinutes = minutes, maxIntervalMinutes = high))
                } else {
                    val low = if (schedule.minIntervalMinutes >= minutes) {
                        ReminderOptions.RANDOM_MIN.lastOrNull { it < minutes } ?: 15
                    } else {
                        schedule.minIntervalMinutes
                    }
                    onScheduleChange(schedule.copy(minIntervalMinutes = low, maxIntervalMinutes = minutes))
                }
            },
            onDismiss = { editingRandom = null },
        )
    }
}

@Composable
private fun ActiveWindowEditor(
    schedule: ReminderConfig,
    onScheduleChange: (ReminderConfig) -> Unit,
    onPickTime: (ScheduleTimeField) -> Unit,
) {
    Spacer(Modifier.height(12.dp))
    Text(
        text = stringResource(R.string.active_hours_title),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ScheduleRangeSelector(
            label = stringResource(R.string.time_from),
            value = clockText(schedule.windowStartMinute),
            modifier = Modifier.weight(1f),
            onClick = { onPickTime(ScheduleTimeField.WINDOW_START) },
        )
        ScheduleRangeSelector(
            label = stringResource(R.string.time_to),
            value = clockText(schedule.windowEndMinute),
            modifier = Modifier.weight(1f),
            onClick = { onPickTime(ScheduleTimeField.WINDOW_END) },
        )
    }
    Text(
        text = stringResource(R.string.schedule_window_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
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
private fun ScheduleRangeSelector(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
fun TimePickerDialog(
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
                Text(stringResource(R.string.action_done))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoiceListDialog(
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
                Text(stringResource(R.string.action_close))
            }
        },
    )
}
