import 'package:material_ui/material_ui.dart';

import '../app_controller.dart';
import '../formatting.dart';
import '../l10n.dart';
import '../models.dart';
import '../stats.dart';
import '../widgets.dart';

class HistoryScreen extends StatefulWidget {
  const HistoryScreen({super.key, required this.controller});
  final AppController controller;

  @override
  State<HistoryScreen> createState() => _HistoryScreenState();
}

class _HistoryScreenState extends State<HistoryScreen> {
  String? _selectedId;
  HistoryFilter _filter = HistoryFilter.all;

  @override
  Widget build(BuildContext context) {
    final controller = widget.controller;
    final t = AppText.of(context);
    final scheme = Theme.of(context).colorScheme;
    final habits = controller.habits;
    final selected =
        controller.habitById(_selectedId) ??
        (habits.isEmpty ? null : habits.first);
    final now = DateTime.now();
    final today = DateTime(now.year, now.month, now.day);
    final entries = selected == null
        ? <CheckIn>[]
        : controller.checkIns
              .where((entry) => entry.habitId == selected.id)
              .toList();
    final filtered = entries.where((entry) {
      switch (_filter) {
        case HistoryFilter.all:
          return true;
        case HistoryFilter.yes:
          return entry.yes;
        case HistoryFilter.no:
          return !entry.yes;
      }
    }).toList();
    final days = dailyCounts(entries, today, 14);
    final periodEntries = entries
        .where(
          (entry) =>
              !localDate(entry.timestamp)
                  .isBefore(DateTime(today.year, today.month, today.day - 13)),
        )
        .toList();
    final grouped = <DateTime, List<CheckIn>>{};
    for (final entry in filtered) {
      final date = localDate(entry.timestamp);
      grouped.putIfAbsent(date, () => []).add(entry);
    }
    final dates = grouped.keys.toList()..sort((a, b) => b.compareTo(a));

    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 12, 20, 28),
      children: [
        ScreenHeader(title: t.historyTitle, subtitle: t.historySubtitle),
        const SizedBox(height: 16),
        if (habits.isEmpty)
          ClarityCard(
            child: EmptyHint(
              icon: Icons.calendar_today_rounded,
              title: t.habitsEmptyTitle,
              text: t.noHabitsHistoryText,
            ),
          )
        else if (selected != null) ...[
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: [
                for (final habit in habits) ...[
                  ChoiceChip(
                    label: Text(habit.name),
                    selected: habit.id == selected.id,
                    onSelected: (_) => setState(() => _selectedId = habit.id),
                  ),
                  const SizedBox(width: 8),
                ],
              ],
            ),
          ),
          const SizedBox(height: 12),
          Text(
            selected.question,
            style: Theme.of(context).textTheme.bodyLarge
                ?.copyWith(color: scheme.onSurfaceVariant),
          ),
          const SizedBox(height: 16),
          if (entries.isEmpty)
            ClarityCard(
              child: EmptyHint(
                icon: Icons.calendar_today_rounded,
                title: t.historyNoCheckIns,
                text: t.historyNoFilterText,
              ),
            )
          else ...[
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                _FilterChip(
                  label: t.filterAll,
                  selected: _filter == HistoryFilter.all,
                  onTap: () => setState(() => _filter = HistoryFilter.all),
                ),
                _FilterChip(
                  label: t.filterYes,
                  selected: _filter == HistoryFilter.yes,
                  onTap: () => setState(() => _filter = HistoryFilter.yes),
                ),
                _FilterChip(
                  label: t.filterNo,
                  selected: _filter == HistoryFilter.no,
                  onTap: () => setState(() => _filter = HistoryFilter.no),
                ),
              ],
            ),
            const SizedBox(height: 14),
            ChartCard(
              days: days,
              filter: _filter,
              periodYes: periodEntries.where((e) => e.yes).length,
              periodNo: periodEntries.where((e) => !e.yes).length,
              periodTotal: periodEntries.length,
            ),
            const SizedBox(height: 16),
            if (filtered.isEmpty)
              ClarityCard(
                child: Column(
                  children: [
                    EmptyHint(
                      icon: Icons.calendar_today_rounded,
                      title: _filter == HistoryFilter.yes
                          ? t.historyNoYes
                          : _filter == HistoryFilter.no
                          ? t.historyNoNo
                          : t.historyNoCheckIns,
                      text: t.historyNoFilterText,
                    ),
                    TextButton(
                      onPressed: () =>
                          setState(() => _filter = HistoryFilter.all),
                      child: Text(t.historyShowAll),
                    ),
                  ],
                ),
              )
            else
              for (final date in dates) ...[
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        dayHeaderText(context, date, today),
                        style: Theme.of(context).textTheme.titleMedium,
                      ),
                    ),
                    Text(
                      t.checkInsCount(grouped[date]!.length),
                      style: Theme.of(context).textTheme.labelMedium
                          ?.copyWith(color: scheme.onSurfaceVariant),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                ClarityCard(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 16,
                    vertical: 6,
                  ),
                  child: Column(
                    children: [
                      for (var i = 0; i < grouped[date]!.length; i++) ...[
                        if (i > 0)
                          Divider(
                            color: scheme.outlineVariant.withValues(alpha: 0.5),
                          ),
                        CheckInRow(
                          entry: grouped[date]![i],
                          caption: formatTime(
                            context,
                            grouped[date]![i].timestamp,
                          ),
                          onDelete: () =>
                              _delete(context, controller, grouped[date]![i]),
                        ),
                      ],
                    ],
                  ),
                ),
                const SizedBox(height: 14),
              ],
          ],
        ],
      ],
    );
  }

  Future<void> _delete(
    BuildContext context,
    AppController controller,
    CheckIn entry,
  ) async {
    final t = AppText.of(context);
    final messenger = ScaffoldMessenger.of(context);
    if (!await controller.deleteCheckIn(entry.id)) return;
    messenger.clearSnackBars();
    messenger.showSnackBar(
      SnackBar(
        content: Text(t.checkInDeleted),
        action: SnackBarAction(
          label: t.undo,
          onPressed: () => controller.undoDelete(),
        ),
      ),
    );
  }
}

class _FilterChip extends StatelessWidget {
  const _FilterChip({
    required this.label,
    required this.selected,
    required this.onTap,
  });
  final String label;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return ChoiceChip(
      label: Text(label),
      selected: selected,
      onSelected: (_) => onTap(),
    );
  }
}

class CheckInRow extends StatelessWidget {
  const CheckInRow({
    super.key,
    required this.entry,
    required this.caption,
    required this.onDelete,
  });
  final CheckIn entry;
  final String caption;
  final VoidCallback onDelete;

  @override
  Widget build(BuildContext context) {
    final t = AppText.of(context);
    final scheme = Theme.of(context).colorScheme;
    final positive = entry.yes;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 7),
      child: Row(
        children: [
          Container(
            width: 38,
            height: 38,
            decoration: BoxDecoration(
              color: positive ? scheme.primaryContainer : scheme.errorContainer,
              shape: BoxShape.circle,
            ),
            child: Icon(
              positive ? Icons.check_rounded : Icons.close_rounded,
              size: 20,
              color: positive
                  ? scheme.onPrimaryContainer
                  : scheme.onErrorContainer,
            ),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  positive ? t.yes : t.no,
                  style: Theme.of(context).textTheme.titleMedium,
                ),
                Text(
                  caption,
                  style: Theme.of(context).textTheme.bodySmall
                      ?.copyWith(color: scheme.onSurfaceVariant),
                ),
              ],
            ),
          ),
          IconButton(
            tooltip: t.deleteCheckInDesc,
            onPressed: onDelete,
            icon: Icon(
              Icons.delete_outline_rounded,
              color: scheme.onSurfaceVariant,
            ),
          ),
        ],
      ),
    );
  }
}

class ChartCard extends StatelessWidget {
  const ChartCard({
    super.key,
    required this.days,
    required this.filter,
    required this.periodTotal,
    required this.periodYes,
    required this.periodNo,
  });

  final List<DayCount> days;
  final HistoryFilter filter;
  final int periodTotal;
  final int periodYes;
  final int periodNo;

  @override
  Widget build(BuildContext context) {
    final t = AppText.of(context);
    final scheme = Theme.of(context).colorScheme;
    final hasData = days.any((day) {
      switch (filter) {
        case HistoryFilter.all:
          return day.total > 0;
        case HistoryFilter.yes:
          return day.yes > 0;
        case HistoryFilter.no:
          return day.no > 0;
      }
    });
    final filterNote = filter == HistoryFilter.yes
        ? t.chartFilterYes
        : filter == HistoryFilter.no
        ? t.chartFilterNo
        : null;
    return ClarityCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(t.chartTitle, style: Theme.of(context).textTheme.titleLarge),
          if (filterNote != null)
            Padding(
              padding: const EdgeInsets.only(top: 2),
              child: Text(
                filterNote,
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: scheme.onSurfaceVariant),
              ),
            ),
          const SizedBox(height: 12),
          Row(
            children: [
              LegendDot(color: scheme.primary, label: t.yes),
              const SizedBox(width: 16),
              LegendDot(color: scheme.error, label: t.no),
            ],
          ),
          const SizedBox(height: 14),
          SizedBox(
            height: 150,
            child: hasData
                ? _BarChart(days: days, filter: filter)
                : Center(
                    child: Text(
                      t.chartNoData,
                      textAlign: TextAlign.center,
                      style: TextStyle(color: scheme.onSurfaceVariant),
                    ),
                  ),
          ),
          if (hasData) ...[
            const SizedBox(height: 6),
            Row(
              children: [
                for (var i = 0; i < days.length; i++)
                  Expanded(
                    child: Center(
                      child: Text(
                        (i == days.length - 1 || i % 2 == (days.length - 1) % 2)
                            ? '${days[i].date.day}'
                            : '',
                        style: Theme.of(context).textTheme.labelSmall
                            ?.copyWith(color: scheme.onSurfaceVariant),
                      ),
                    ),
                  ),
              ],
            ),
          ],
          const SizedBox(height: 14),
          Divider(color: scheme.outlineVariant.withValues(alpha: 0.6)),
          const SizedBox(height: 12),
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                t.chartSummaryYes(periodYes),
                style: Theme.of(context).textTheme.labelMedium
                    ?.copyWith(color: scheme.onSurfaceVariant),
              ),
              Text(
                t.chartSummaryNo(periodNo),
                style: Theme.of(context).textTheme.labelMedium
                    ?.copyWith(color: scheme.onSurfaceVariant),
              ),
              Text(
                t.chartSummaryTotal(periodTotal),
                style: Theme.of(context).textTheme.labelMedium
                    ?.copyWith(color: scheme.onSurfaceVariant),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _BarChart extends StatelessWidget {
  const _BarChart({required this.days, required this.filter});
  final List<DayCount> days;
  final HistoryFilter filter;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final maxCount = days.fold<int>(1, (current, day) {
      final count = filter == HistoryFilter.all
          ? day.total
          : filter == HistoryFilter.yes
          ? day.yes
          : day.no;
      return count > current ? count : current;
    });
    return LayoutBuilder(
      builder: (context, constraints) => Row(
        crossAxisAlignment: CrossAxisAlignment.end,
        children: [
          for (final day in days)
            Expanded(
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 2),
                child: _Bar(
                  day: day,
                  filter: filter,
                  maxCount: maxCount,
                  maxHeight: constraints.maxHeight - 4,
                  scheme: scheme,
                ),
              ),
            ),
        ],
      ),
    );
  }
}

class _Bar extends StatelessWidget {
  const _Bar({
    required this.day,
    required this.filter,
    required this.maxCount,
    required this.maxHeight,
    required this.scheme,
  });
  final DayCount day;
  final HistoryFilter filter;
  final int maxCount;
  final double maxHeight;
  final ColorScheme scheme;

  @override
  Widget build(BuildContext context) {
    final yesCount = filter == HistoryFilter.no ? 0 : day.yes;
    final noCount = filter == HistoryFilter.yes ? 0 : day.no;
    if (yesCount == 0 && noCount == 0) {
      return Align(
        alignment: Alignment.bottomCenter,
        child: Container(
          height: 3,
          margin: const EdgeInsets.symmetric(horizontal: 6),
          decoration: BoxDecoration(
            color: scheme.outlineVariant,
            borderRadius: BorderRadius.circular(2),
          ),
        ),
      );
    }
    const minBar = 6.0;
    const gap = 2.0;
    final yesHeight = yesCount > 0
        ? (yesCount / maxCount * maxHeight).clamp(minBar, maxHeight)
        : 0.0;
    final noHeight = noCount > 0
        ? (noCount / maxCount * maxHeight).clamp(minBar, maxHeight)
        : 0.0;
    return Column(
      mainAxisAlignment: MainAxisAlignment.end,
      children: [
        if (noCount > 0)
          Container(
            height: noHeight,
            constraints: const BoxConstraints(minHeight: minBar),
            decoration: BoxDecoration(
              color: scheme.error,
              borderRadius: BorderRadius.circular(4),
            ),
          ),
        if (yesCount > 0 && noCount > 0) const SizedBox(height: gap),
        if (yesCount > 0)
          Container(
            height: yesHeight,
            constraints: const BoxConstraints(minHeight: minBar),
            decoration: BoxDecoration(
              color: scheme.primary,
              borderRadius: BorderRadius.circular(4),
            ),
          ),
      ],
    );
  }
}
