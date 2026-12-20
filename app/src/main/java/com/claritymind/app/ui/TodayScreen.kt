package com.claritymind.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.claritymind.app.MainViewModel
import com.claritymind.app.R
import com.claritymind.app.data.Answer
import com.claritymind.app.domain.OverallStats
import com.claritymind.app.domain.ReminderMode
import com.claritymind.app.domain.Stats
import com.claritymind.app.ui.theme.LocalIsDarkTheme
import com.claritymind.app.util.answersGenitive
import com.claritymind.app.util.formatFullDate
import com.claritymind.app.util.nextTriggerText
import com.claritymind.app.util.relativeDateTime
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Composable
fun TodayScreen(
    state: MainViewModel.UiState,
    modifier: Modifier = Modifier,
    onAnswer: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val stats = remember(state.answers, today) { Stats.overall(state.answers, today, zone) }
    val config = state.settings.reminders
    val hour = LocalTime.now(zone).hour
    val greeting = when (hour) {
        in 5..11 -> "Доброе утро"
        in 12..17 -> "Добрый день"
        in 18..22 -> "Добрый вечер"
        else -> "Доброй ночи"
    }
    val heroCaption = if (config.enabled) {
        "Следующий вопрос — ${nextTriggerText(state.nextTriggerAt, today, zone)}"
    } else {
        "Автоматические вопросы выключены"
    }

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
                        text = formatFullDate(today),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_stat_clarity),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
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

        if (!config.enabled) {
            item(key = "disabled") {
                RemindersOffCard(onOpenSettings = onOpenSettings)
            }
        }

        item(key = "hero") {
            CheckInHero(
                caption = heroCaption,
                mode = config.mode,
                enabled = config.enabled,
                onAnswer = onAnswer,
            )
        }

        item(key = "stats") {
            StatsRow(stats)
        }

        item(key = "recent") {
            RecentAnswersCard(
                answers = state.answers,
                today = today,
                zone = zone,
                onOpenHistory = onOpenHistory,
            )
        }
    }
}

@Composable
private fun CheckInHero(
    caption: String,
    mode: ReminderMode,
    enabled: Boolean,
    onAnswer: (Boolean) -> Unit,
) {
    val dark = LocalIsDarkTheme.current
    val gradient = if (dark) {
        listOf(Color(0xFF0D5B55), Color(0xFF12857C))
    } else {
        listOf(Color(0xFF0B6F67), Color(0xFF10A396))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(gradient)),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.07f),
                radius = size.width * 0.42f,
                center = Offset(size.width * 0.98f, size.height * 0.02f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.width * 0.30f,
                center = Offset(size.width * 0.02f, size.height * 0.98f),
            )
        }
        Column(Modifier.padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (enabled) Color(0xFFA7F3D0) else Color.White.copy(alpha = 0.45f)),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        !enabled -> "Напоминания выключены"
                        mode == ReminderMode.RANDOM -> "Случайная проверка"
                        else -> "Проверка"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.86f),
                    letterSpacing = 0.3.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Ты трезв сейчас?",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.82f),
            )
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onAnswer(true) },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0B5F58),
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text("Да, трезв", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onAnswer(false) },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White.copy(alpha = 0.08f),
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text("Нет, выпил", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Ответ в уведомлении тоже засчитывается",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.62f),
            )
        }
    }
}

@Composable
private fun RemindersOffCard(onOpenSettings: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Напоминания выключены",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Включи их, чтобы получать вопросы.",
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
                Text("Включить")
            }
        }
    }
}

@Composable
private fun StatsRow(stats: OverallStats) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatCard(
            modifier = Modifier.weight(1f),
            label = "Трезвых за 7 дней",
            value = stats.last7Percent?.let { "$it%" } ?: "—",
            caption = if (stats.last7Total > 0) {
                "${stats.last7Sober} из ${stats.last7Total} ${answersGenitive(stats.last7Total)}"
            } else {
                "нет данных за неделю"
            },
            progress = stats.last7Percent?.let { it / 100f },
        )
        StatCard(
            modifier = Modifier.weight(1f),
            label = "Серия трезвых",
            value = if (stats.total == 0) "—" else stats.currentSoberStreak.toString(),
            caption = when {
                stats.total == 0 -> "начни отмечаться"
                stats.currentSoberStreak == 0 -> "последний ответ — «Выпил»"
                else -> "подряд без «Выпил»"
            },
            progress = null,
        )
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    caption: String,
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(158.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            } else {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun RecentAnswersCard(
    answers: List<Answer>,
    today: LocalDate,
    zone: ZoneId,
    onOpenHistory: () -> Unit,
) {
    ClarityCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Последние ответы",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (answers.isNotEmpty()) {
                TextButton(
                    onClick = onOpenHistory,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text("Вся история")
                }
            }
        }
        if (answers.isEmpty()) {
            EmptyHint(
                icon = Icons.Rounded.Notifications,
                title = "Пока пусто",
                text = "Ответь на первый вопрос — и здесь появится история.",
            )
        } else {
            answers.take(3).forEachIndexed { index, answer ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
                AnswerRow(
                    answer = answer,
                    caption = relativeDateTime(answer.timestamp, today, zone),
                )
            }
        }
    }
}
