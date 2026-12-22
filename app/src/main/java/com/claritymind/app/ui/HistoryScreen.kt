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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.claritymind.app.MainViewModel
import com.claritymind.app.R
import com.claritymind.app.data.Habit
import com.claritymind.app.domain.DayCount
import com.claritymind.app.domain.HistoryFilter
import com.claritymind.app.domain.Stats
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
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val filter = state.historyFilter
    var selectedId by rememberSaveable { mutableStateOf(state.habits.firstOrNull()?.id) }
    val selected = state.habits.firstOrNull { it.id == selectedId } ?: state.habits.firstOrNull()
    val habitEntries = remember(state.checkIns, selected?.id) {
        if (selected == null) emptyList() else state.checkIns.filter { it.habitId == selected.id }
    }
    val filtered = remember(habitEntries, filter) {
        when (filter) {
            HistoryFilter.ALL -> habitEntries
            HistoryFilter.YES -> habitEntries.filter { it.yes }
            HistoryFilter.NO -> habitEntries.filter { !it.yes }
        }
    }
    val days = remember(habitEntries, today) { Stats.dailyCounts(habitEntries, today, 14, zone) }
    val periodEntries = remember(habitEntries, today) {
        habitEntries.filter { Stats.localDate(it.timestamp, zone) >= today.minusDays(13) }
    }
    val grouped = remember(filtered, zone) {
        filtered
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
            ScreenHeader(
                title = stringResource(R.string.history_title),
                subtitle = stringResource(R.string.history_subtitle),
            )
        }

        if (state.habits.isEmpty()) {
            item(key = "no-habits") {
                ClarityCard {
                    EmptyHint(
                        icon = Icons.Rounded.DateRange,
                        title = stringResource(R.string.habits_empty_title),
                        text = stringResource(R.string.no_habits_history_text),
                    )
                }
            }
        } else if (selected != null) {
            item(key = "habit-selector") {
                HabitSelector(
                    habits = state.habits,
                    selectedId = selected.id,
                    onSelect = { selectedId = it },
                )
            }

            item(key = "selected-question") {
                Text(
                    text = selected.question,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (habitEntries.isEmpty()) {
                item(key = "empty") {
                    ClarityCard {
                        EmptyHint(
                            icon = Icons.Rounded.DateRange,
                            title = stringResource(R.string.history_no_checkins),
                            text = stringResource(R.string.history_no_filter_text),
                        )
                    }
                }
            } else {
                item(key = "filter") {
                    FilterRow(selected = filter, onFilterChange = onFilterChange)
                }
                item(key = "chart") {
                    ChartCard(
                        days = days,
                        filter = filter,
                        periodTotal = periodEntries.size,
                        periodYes = periodEntries.count { it.yes },
                        periodNo = periodEntries.count { !it.yes },
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "empty-filter") {
                        ClarityCard {
                            EmptyHint(
                                icon = Icons.Rounded.DateRange,
                                title = stringResource(
                                    when (filter) {
                                        HistoryFilter.YES -> R.string.history_no_yes
                                        HistoryFilter.NO -> R.string.history_no_no
                                        HistoryFilter.ALL -> R.string.history_no_checkins
                                    },
                                ),
                                text = stringResource(R.string.history_no_filter_text),
                            )
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                TextButton(onClick = { onFilterChange(HistoryFilter.ALL) }) {
                                    Text(stringResource(R.string.history_show_all))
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
                                        text = dayHeaderText(context, date, today),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = pluralStringResource(
                                            R.plurals.check_ins_count,
                                            list.size,
                                            list.size,
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                ClarityCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                                    list.forEachIndexed { index, entry ->
                                        if (index > 0) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            )
                                        }
                                        CheckInRow(
                                            checkIn = entry,
                                            caption = formatTime(entry.timestamp, zone),
                                            onDelete = { onDelete(entry.id) },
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HabitSelector(
    habits: List<Habit>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(habits, key = { it.id }) { habit ->
            FilterChip(
                selected = habit.id == selectedId,
                onClick = { onSelect(habit.id) },
                label = { Text(habit.name, maxLines = 1) },
            )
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
        HistoryFilter.ALL to R.string.history_filter_all,
        HistoryFilter.YES to R.string.history_filter_yes,
        HistoryFilter.NO to R.string.history_filter_no,
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (filter, labelRes) ->
            SegmentedButton(
                selected = selected == filter,
                onClick = { onFilterChange(filter) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = { Text(stringResource(labelRes), maxLines = 1) },
            )
        }
    }
}

@Composable
private fun ChartCard(
    days: List<DayCount>,
    filter: HistoryFilter,
    periodTotal: Int,
    periodYes: Int,
    periodNo: Int,
) {
    val colors = MaterialTheme.colorScheme
    val hasData = days.any { day ->
        when (filter) {
            HistoryFilter.ALL -> day.total > 0
            HistoryFilter.YES -> day.yes > 0
            HistoryFilter.NO -> day.no > 0
        }
    }
    val filterNote = when (filter) {
        HistoryFilter.ALL -> null
        HistoryFilter.YES -> stringResource(R.string.chart_filter_yes)
        HistoryFilter.NO -> stringResource(R.string.chart_filter_no)
    }

    ClarityCard {
        Text(
            text = stringResource(R.string.chart_title),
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
            LegendDot(color = colors.primary, label = stringResource(R.string.state_yes))
            LegendDot(color = colors.error, label = stringResource(R.string.state_no))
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
                    text = stringResource(R.string.chart_no_data),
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
                text = stringResource(R.string.chart_summary_yes, periodYes),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.chart_summary_no, periodNo),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.chart_summary_total, periodTotal),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CheckInBarChart(days: List<DayCount>, filter: HistoryFilter) {
    val yesColor = MaterialTheme.colorScheme.primary
    val noColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val stubColor = MaterialTheme.colorScheme.outlineVariant
    val maxCount = remember(days, filter) {
        maxOf(
            1,
            days.maxOfOrNull { day ->
                when (filter) {
                    HistoryFilter.ALL -> day.yes + day.no
                    HistoryFilter.YES -> day.yes
                    HistoryFilter.NO -> day.no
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
            val yesCount = if (filter == HistoryFilter.NO) 0 else day.yes
            val noCount = if (filter == HistoryFilter.YES) 0 else day.no

            if (yesCount == 0 && noCount == 0) {
                drawRoundRect(
                    color = stubColor,
                    topLeft = Offset(x, bottom - stubHeight),
                    size = Size(barWidth, stubHeight),
                    cornerRadius = CornerRadius(stubHeight / 2f, stubHeight / 2f),
                )
                return@forEachIndexed
            }

            var cursor = bottom
            if (yesCount > 0) {
                val height = maxOf(yesCount.toFloat() / maxCount * usable, minBar)
                drawRoundRect(
                    color = yesColor,
                    topLeft = Offset(x, cursor - height),
                    size = Size(barWidth, height),
                    cornerRadius = radius,
                )
                cursor -= height + gap
            }
            if (noCount > 0) {
                val height = maxOf(noCount.toFloat() / maxCount * usable, minBar)
                drawRoundRect(
                    color = noColor,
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
