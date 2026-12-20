package com.claritymind.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.claritymind.app.MainViewModel
import com.claritymind.app.domain.DayCount
import com.claritymind.app.domain.HistoryFilter
import com.claritymind.app.domain.Stats
import com.claritymind.app.util.answersCount
import com.claritymind.app.util.dayHeaderText
import com.claritymind.app.util.formatTime
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HistoryScreen(
    state: MainViewModel.UiState,
    modifier: Modifier = Modifier,
    onFilterChange: (HistoryFilter) -> Unit,
    onDelete: (String) -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val filter = state.historyFilter

    val filteredAnswers = remember(state.answers, filter) {
        when (filter) {
            HistoryFilter.ALL -> state.answers
            HistoryFilter.SOBER -> state.answers.filter { it.sober }
            HistoryFilter.DRANK -> state.answers.filter { !it.sober }
        }
    }
    val days = remember(state.answers, today) { Stats.dailyCounts(state.answers, today, 14, zone) }
    val periodAnswers = remember(state.answers, today) {
        state.answers.filter { Stats.localDate(it.timestamp, zone) >= today.minusDays(13) }
    }
    val grouped = remember(filteredAnswers, zone) {
        filteredAnswers
            .groupBy { Stats.localDate(it.timestamp, zone) }
            .entries
            .sortedByDescending { it.key }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") {
            Column {
                ScreenHeader(title = "История", subtitle = "Ответы и график трезвости")
                Spacer(Modifier.height(16.dp))
                FilterRow(selected = filter, onFilterChange = onFilterChange)
            }
        }

        if (state.answers.isEmpty()) {
            item(key = "empty") {
                ClarityCard {
                    EmptyHint(
                        icon = Icons.Rounded.DateRange,
                        title = "Пока нет ответов",
                        text = "Когда придёт первый вопрос, ответь «Да» или «Нет» — здесь появится график и история.",
                    )
                }
            }
        } else {
            item(key = "chart") {
                ChartCard(
                    days = days,
                    filter = filter,
                    periodTotal = periodAnswers.size,
                    periodSober = periodAnswers.count { it.sober },
                    periodDrank = periodAnswers.count { !it.sober },
                )
            }

            if (filteredAnswers.isEmpty()) {
                item(key = "empty-filter") {
                    ClarityCard {
                        EmptyHint(
                            icon = Icons.Rounded.DateRange,
                            title = when (filter) {
                                HistoryFilter.SOBER -> "Нет ответов «Трезв»"
                                HistoryFilter.DRANK -> "Нет ответов «Выпил»"
                                HistoryFilter.ALL -> "Пока нет ответов"
                            },
                            text = "Выбери другой фильтр или ответь на следующий вопрос.",
                        )
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            TextButton(onClick = { onFilterChange(HistoryFilter.ALL) }) {
                                Text("Показать все ответы")
                            }
                        }
                    }
                }
            } else {
                grouped.forEach { (date, list) ->
                    item(key = "day-" + date.toString()) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp, top = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = dayHeaderText(date, today),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = answersCount(list.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ClarityCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                                list.forEachIndexed { index, answer ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        )
                                    }
                                    AnswerRow(
                                        answer = answer,
                                        caption = formatTime(answer.timestamp, zone),
                                        onDelete = { onDelete(answer.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterRow(
    selected: HistoryFilter,
    onFilterChange: (HistoryFilter) -> Unit,
) {
    val options = listOf(
        HistoryFilter.ALL to "Все",
        HistoryFilter.SOBER to "Трезв",
        HistoryFilter.DRANK to "Выпил",
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (filter, label) ->
            SegmentedButton(
                selected = selected == filter,
                onClick = { onFilterChange(filter) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = { Text(label, maxLines = 1) },
            )
        }
    }
}

@Composable
private fun ChartCard(
    days: List<DayCount>,
    filter: HistoryFilter,
    periodTotal: Int,
    periodSober: Int,
    periodDrank: Int,
) {
    val colors = MaterialTheme.colorScheme
    val hasData = days.any { day ->
        when (filter) {
            HistoryFilter.ALL -> day.total > 0
            HistoryFilter.SOBER -> day.sober > 0
            HistoryFilter.DRANK -> day.drank > 0
        }
    }
    val filterNote = when (filter) {
        HistoryFilter.ALL -> null
        HistoryFilter.SOBER -> "Показаны только ответы «Трезв»"
        HistoryFilter.DRANK -> "Показаны только ответы «Выпил»"
    }

    ClarityCard {
        Text(
            text = "Последние 14 дней",
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface,
        )
        if (filterNote != null) {
            Text(
                text = filterNote,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LegendDot(color = colors.primary, label = "Трезв")
            LegendDot(color = colors.error, label = "Выпил")
        }
        Spacer(Modifier.height(14.dp))
        if (hasData) {
            CheckInBarChart(days = days, filter = filter)
            Spacer(Modifier.height(6.dp))
            DayAxisLabels(days)
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "За последние 14 дней подходящих ответов нет",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Трезв: $periodSober",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = "Выпил: $periodDrank",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = "Всего: $periodTotal",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CheckInBarChart(days: List<DayCount>, filter: HistoryFilter) {
    val soberColor = MaterialTheme.colorScheme.primary
    val drankColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val stubColor = MaterialTheme.colorScheme.outlineVariant
    val maxCount = remember(days, filter) {
        maxOf(
            1,
            days.maxOfOrNull { day ->
                when (filter) {
                    HistoryFilter.ALL -> day.sober + day.drank
                    HistoryFilter.SOBER -> day.sober
                    HistoryFilter.DRANK -> day.drank
                }
            } ?: 1,
        )
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp),
    ) {
        val gap = 2.dp.toPx()
        val bottom = size.height
        val gridHeight = size.height - 4.dp.toPx()
        // Leave room for the gap between stacked segments so a full bar never passes the top grid line.
        val usable = gridHeight - gap
        val gridStroke = 1.dp.toPx() * 0.6f
        for (step in 0..2) {
            val y = bottom - gridHeight * step / 2f
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = gridStroke,
            )
        }
        if (days.isEmpty()) return@Canvas

        val slot = size.width / days.size
        val barWidth = slot * 0.52f
        val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        val minBar = 5.dp.toPx()
        val stubHeight = 3.dp.toPx()

        days.forEachIndexed { index, day ->
            val x = index * slot + (slot - barWidth) / 2f
            val soberCount = if (filter == HistoryFilter.DRANK) 0 else day.sober
            val drankCount = if (filter == HistoryFilter.SOBER) 0 else day.drank

            if (soberCount == 0 && drankCount == 0) {
                drawRoundRect(
                    color = stubColor,
                    topLeft = Offset(x, bottom - stubHeight),
                    size = Size(barWidth, stubHeight),
                    cornerRadius = CornerRadius(stubHeight / 2f, stubHeight / 2f),
                )
                return@forEachIndexed
            }

            var cursor = bottom
            if (soberCount > 0) {
                val height = maxOf(soberCount.toFloat() / maxCount * usable, minBar)
                drawRoundRect(
                    color = soberColor,
                    topLeft = Offset(x, cursor - height),
                    size = Size(barWidth, height),
                    cornerRadius = radius,
                )
                cursor -= height + gap
            }
            if (drankCount > 0) {
                val height = maxOf(drankCount.toFloat() / maxCount * usable, minBar)
                drawRoundRect(
                    color = drankColor,
                    topLeft = Offset(x, cursor - height),
                    size = Size(barWidth, height),
                    cornerRadius = radius,
                )
            }
        }
    }
}

@Composable
private fun DayAxisLabels(days: List<DayCount>) {
    Row(modifier = Modifier.fillMaxWidth()) {
        days.forEachIndexed { index, day ->
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                val show = index == days.lastIndex || index % 2 == days.lastIndex % 2
                if (show) {
                    Text(
                        text = day.date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
