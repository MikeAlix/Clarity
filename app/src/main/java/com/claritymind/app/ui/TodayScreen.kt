package com.claritymind.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.claritymind.app.MainViewModel
import com.claritymind.app.R
import com.claritymind.app.data.Habit
import com.claritymind.app.data.HabitLimits
import com.claritymind.app.domain.HabitStats
import com.claritymind.app.domain.Stats
import com.claritymind.app.util.capitalizeFirst
import com.claritymind.app.util.formatFullDate
import com.claritymind.app.util.nextTriggerText
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Composable
fun TodayScreen(
    state: MainViewModel.UiState,
    modifier: Modifier = Modifier,
    onAnswer: (String, Boolean) -> Unit,
    onAddHabit: (String, String) -> Boolean,
    onUpdateHabit: (String, String, String) -> Boolean,
    onDeleteHabit: (String) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val config = state.settings.reminders
    val hour = LocalTime.now(zone).hour
    val greeting = stringResource(
        when (hour) {
            in 5..11 -> R.string.greeting_morning
            in 12..17 -> R.string.greeting_day
            in 18..22 -> R.string.greeting_evening
            else -> R.string.greeting_night
        },
    )
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingHabit = state.habits.firstOrNull { it.id == editingId }
    val deletingHabit = state.habits.firstOrNull { it.id == deletingId }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = formatFullDate(context, today),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_stat_clarity),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }

        if (!state.notificationsAllowed) {
            item(key = "permission") {
                NotificationPermissionCard(
                    onAllow = onRequestPermission,
                    onOpenSettings = onOpenNotificationSettings,
                )
            }
        }

        if (config.enabled && state.habits.isNotEmpty()) {
            item(key = "reminder") {
                ClarityCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)) {
                    Text(
                        text = stringResource(
                            R.string.next_reminder,
                            capitalizeFirst(nextTriggerText(context, state.nextTriggerAt, today, zone), locale),
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.reminders_rotate_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        } else if (!config.enabled && state.habits.isNotEmpty()) {
            item(key = "reminders-off") {
                RemindersOffCard(onOpenSettings = onOpenSettings)
            }
        }

        item(key = "habits-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.my_habits),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        editingId = null
                        showEditor = true
                    },
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.add_habit))
                }
            }
        }

        if (state.habits.isEmpty()) {
            item(key = "empty") {
                HabitsEmptyCard(
                    onAdd = {
                        editingId = null
                        showEditor = true
                    },
                )
            }
        } else {
            items(state.habits, key = { it.id }) { habit ->
                val entries = remember(state.checkIns, habit.id) {
                    state.checkIns.filter { it.habitId == habit.id }
                }
                val stats = remember(entries, today) { Stats.overall(entries, today, zone) }
                HabitCard(
                    habit = habit,
                    stats = stats,
                    onAnswer = { yes -> onAnswer(habit.id, yes) },
                    onEdit = {
                        editingId = habit.id
                        showEditor = true
                    },
                    onDelete = { deletingId = habit.id },
                )
            }
            item(key = "rotation-hint") {
                Text(
                    text = stringResource(R.string.reminders_rotate_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showEditor) {
        HabitEditorDialog(
            habit = editingHabit,
            onDismiss = { showEditor = false },
            onSave = { name, question ->
                val saved = if (editingHabit == null) {
                    onAddHabit(name, question)
                } else {
                    onUpdateHabit(editingHabit.id, name, question)
                }
                if (saved) showEditor = false
                saved
            },
        )
    }

    if (deletingHabit != null) {
        AlertDialog(
            onDismissRequest = { deletingId = null },
            title = { Text(stringResource(R.string.delete_habit_title, deletingHabit.name)) },
            text = { Text(stringResource(R.string.delete_habit_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingId = null
                        onDeleteHabit(deletingHabit.id)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun HabitsEmptyCard(onAdd: () -> Unit) {
    ClarityCard {
        EmptyHint(
            icon = Icons.Rounded.Add,
            title = stringResource(R.string.habits_empty_title),
            text = stringResource(R.string.habits_empty_text),
        )
        Button(
            onClick = onAdd,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            Text(stringResource(R.string.add_first_habit))
        }
    }
}

@Composable
private fun HabitCard(
    habit: Habit,
    stats: HabitStats,
    onAnswer: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    ClarityCard {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = habit.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 8.dp),
            )
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.edit_habit_desc),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.delete_habit_desc),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = habit.question,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 2.dp),
        )
        Text(
            text = if (stats.last7Total > 0) {
                stringResource(R.string.last7_yes, stats.last7Percent ?: 0)
            } else {
                stringResource(R.string.last7_no_data)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp),
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onAnswer(true) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(stringResource(R.string.state_yes), maxLines = 1)
            }
            OutlinedButton(
                onClick = { onAnswer(false) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(stringResource(R.string.state_no), maxLines = 1)
            }
        }
    }
}

@Composable
private fun RemindersOffCard(onOpenSettings: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.reminders_off_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.reminders_off_card_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = onOpenSettings,
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(stringResource(R.string.action_turn_on))
            }
        }
    }
}

@Composable
private fun HabitEditorDialog(
    habit: Habit?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Boolean,
) {
    var name by rememberSaveable(habit?.id) { mutableStateOf(habit?.name.orEmpty()) }
    var question by rememberSaveable(habit?.id) { mutableStateOf(habit?.question.orEmpty()) }
    var submitted by rememberSaveable(habit?.id) { mutableStateOf(false) }
    var saveFailed by rememberSaveable(habit?.id) { mutableStateOf(false) }
    val nameError = submitted && name.isBlank()
    val questionError = submitted && question.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (habit == null) R.string.habit_dialog_add_title else R.string.habit_dialog_edit_title,
                ),
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= HabitLimits.MAX_NAME_LENGTH) name = it },
                    label = { Text(stringResource(R.string.habit_name_label)) },
                    placeholder = { Text(stringResource(R.string.habit_name_hint)) },
                    singleLine = true,
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text(stringResource(R.string.habit_name_required)) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = question,
                    onValueChange = { if (it.length <= HabitLimits.MAX_QUESTION_LENGTH) question = it },
                    label = { Text(stringResource(R.string.habit_question_label)) },
                    placeholder = { Text(stringResource(R.string.habit_question_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    isError = questionError,
                    supportingText = if (questionError) {
                        { Text(stringResource(R.string.habit_question_required)) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.habit_answer_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                if (saveFailed) {
                    Text(
                        text = stringResource(R.string.habit_save_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    submitted = true
                    if (name.isNotBlank() && question.isNotBlank()) {
                        saveFailed = !onSave(name.trim(), question.trim())
                    }
                },
            ) {
                Text(
                    stringResource(if (habit == null) R.string.action_add else R.string.action_save),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
