import 'package:material_ui/material_ui.dart';

import 'l10n.dart';
import 'models.dart';
import 'reminder_math.dart';

class HabitScheduleEditor extends StatelessWidget {
  const HabitScheduleEditor({
    super.key,
    required this.schedule,
    required this.onChanged,
  });

  final ReminderConfig schedule;
  final ValueChanged<ReminderConfig> onChanged;

  @override
  Widget build(BuildContext context) {
    final t = AppText.of(context);
    final scheme = Theme.of(context).colorScheme;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    t.scheduleSectionTitle,
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                  Text(
                    t.scheduleEnabledLabel,
                    style: Theme.of(context).textTheme.bodySmall
                        ?.copyWith(color: scheme.onSurfaceVariant),
                  ),
                ],
              ),
            ),
            Switch(
              value: schedule.enabled,
              onChanged: (value) =>
                  onChanged(schedule.copyWith(enabled: value)),
            ),
          ],
        ),
        if (schedule.enabled) ...[
          const SizedBox(height: 10),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              _ModeChip(
                label: t.scheduleModeDaily,
                selected: schedule.mode == ReminderMode.daily,
                onTap: () =>
                    onChanged(schedule.copyWith(mode: ReminderMode.daily)),
              ),
              _ModeChip(
                label: t.modeFixed,
                selected: schedule.mode == ReminderMode.fixed,
                onTap: () =>
                    onChanged(schedule.copyWith(mode: ReminderMode.fixed)),
              ),
              _ModeChip(
                label: t.modeRandom,
                selected: schedule.mode == ReminderMode.random,
                onTap: () =>
                    onChanged(schedule.copyWith(mode: ReminderMode.random)),
              ),
            ],
          ),
          const SizedBox(height: 12),
          if (schedule.mode == ReminderMode.daily)
            _TimeTile(
              label: t.scheduleTimeLabel,
              value: clockText(schedule.dailyMinute),
              onTap: () async {
                final picked = await _pickTime(
                  context,
                  t.scheduleTimeTitle,
                  schedule.dailyMinute,
                );
                if (picked != null) {
                  onChanged(schedule.copyWith(dailyMinute: picked));
                }
              },
            ),
          if (schedule.mode == ReminderMode.fixed) ...[
            Text(
              t.askEvery,
              style: Theme.of(context).textTheme.labelMedium
                  ?.copyWith(color: scheme.onSurfaceVariant),
            ),
            const SizedBox(height: 6),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                for (final minutes in fixedIntervals)
                  _ModeChip(
                    label: t.intervalLabel(minutes),
                    selected: schedule.intervalMinutes == minutes,
                    onTap: () =>
                        onChanged(schedule.copyWith(intervalMinutes: minutes)),
                  ),
              ],
            ),
            const _Gap(12),
            _ActiveWindow(schedule: schedule, onChanged: onChanged),
          ],
          if (schedule.mode == ReminderMode.random) ...[
            Text(
              t.randomInterval,
              style: Theme.of(context).textTheme.labelMedium
                  ?.copyWith(color: scheme.onSurfaceVariant),
            ),
            const SizedBox(height: 6),
            Row(
              children: [
                Expanded(
                  child: _TimeTile(
                    label: t.randomFrom,
                    value: t.intervalLabel(schedule.minIntervalMinutes),
                    onTap: () async {
                      final picked = await _pickOption(
                        context,
                        t.randomMinTitle,
                        randomMinOptions,
                        schedule.minIntervalMinutes,
                        t.intervalLabel,
                      );
                      if (picked == null) return;
                      final highCandidates = randomMaxOptions
                          .where((e) => e > picked)
                          .toList();
                      final high = schedule.maxIntervalMinutes <= picked
                          ? (highCandidates.isEmpty
                                ? 240
                                : highCandidates.first)
                          : schedule.maxIntervalMinutes;
                      onChanged(
                        schedule.copyWith(
                          minIntervalMinutes: picked,
                          maxIntervalMinutes: high,
                        ),
                      );
                    },
                  ),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: _TimeTile(
                    label: t.randomTo,
                    value: t.intervalLabel(schedule.maxIntervalMinutes),
                    onTap: () async {
                      final picked = await _pickOption(
                        context,
                        t.randomMaxTitle,
                        randomMaxOptions,
                        schedule.maxIntervalMinutes,
                        t.intervalLabel,
                      );
                      if (picked == null) return;
                      final lowCandidates = randomMinOptions
                          .where((e) => e < picked)
                          .toList();
                      final low = schedule.minIntervalMinutes >= picked
                          ? (lowCandidates.isEmpty ? 15 : lowCandidates.last)
                          : schedule.minIntervalMinutes;
                      onChanged(
                        schedule.copyWith(
                          minIntervalMinutes: low,
                          maxIntervalMinutes: picked,
                        ),
                      );
                    },
                  ),
                ),
              ],
            ),
            const SizedBox(height: 6),
            Text(
              t.randomHint,
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: scheme.onSurfaceVariant),
            ),
            const _Gap(12),
            _ActiveWindow(schedule: schedule, onChanged: onChanged),
          ],
        ],
      ],
    );
  }

  Future<int?> _pickTime(
    BuildContext context,
    String title,
    int minuteOfDay,
  ) async {
    final picked = await showTimePicker(
      context: context,
      initialTime: TimeOfDay(hour: minuteOfDay ~/ 60, minute: minuteOfDay % 60),
      helpText: title,
    );
    return picked == null ? null : picked.hour * 60 + picked.minute;
  }

  Future<int?> _pickOption(
    BuildContext context,
    String title,
    List<int> options,
    int selected,
    String Function(int) label,
  ) {
    return showDialog<int>(
      context: context,
      builder: (dialogContext) => SimpleDialog(
        title: Text(title),
        children: [
          for (final option in options)
            SimpleDialogOption(
              onPressed: () => Navigator.pop(dialogContext, option),
              child: Row(
                children: [
                  Icon(
                    option == selected
                        ? Icons.radio_button_checked
                        : Icons.radio_button_unchecked,
                  ),
                  const SizedBox(width: 10),
                  Text(label(option)),
                ],
              ),
            ),
        ],
      ),
    );
  }
}

class _ActiveWindow extends StatelessWidget {
  const _ActiveWindow({required this.schedule, required this.onChanged});

  final ReminderConfig schedule;
  final ValueChanged<ReminderConfig> onChanged;

  @override
  Widget build(BuildContext context) {
    final t = AppText.of(context);
    final scheme = Theme.of(context).colorScheme;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          t.activeHoursTitle,
          style: Theme.of(context).textTheme.labelMedium
              ?.copyWith(color: scheme.onSurfaceVariant),
        ),
        const SizedBox(height: 6),
        Row(
          children: [
            Expanded(
              child: _TimeTile(
                label: t.timeFrom,
                value: clockText(schedule.windowStartMinute),
                onTap: () async {
                  final picked = await showTimePicker(
                    context: context,
                    initialTime: TimeOfDay(
                      hour: schedule.windowStartMinute ~/ 60,
                      minute: schedule.windowStartMinute % 60,
                    ),
                    helpText: t.activeStartTitle,
                  );
                  if (picked != null) {
                    onChanged(
                      schedule.copyWith(
                        windowStartMinute: picked.hour * 60 + picked.minute,
                      ),
                    );
                  }
                },
              ),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: _TimeTile(
                label: t.timeTo,
                value: clockText(schedule.windowEndMinute),
                onTap: () async {
                  final picked = await showTimePicker(
                    context: context,
                    initialTime: TimeOfDay(
                      hour: schedule.windowEndMinute ~/ 60,
                      minute: schedule.windowEndMinute % 60,
                    ),
                    helpText: t.activeEndTitle,
                  );
                  if (picked != null) {
                    onChanged(
                      schedule.copyWith(
                        windowEndMinute: picked.hour * 60 + picked.minute,
                      ),
                    );
                  }
                },
              ),
            ),
          ],
        ),
        const SizedBox(height: 6),
        Text(
          t.scheduleWindowHint,
          style: Theme.of(context).textTheme.bodySmall
              ?.copyWith(color: scheme.onSurfaceVariant),
        ),
      ],
    );
  }
}

class _TimeTile extends StatelessWidget {
  const _TimeTile({
    required this.label,
    required this.value,
    required this.onTap,
  });

  final String label;
  final String value;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Material(
      color: scheme.surfaceContainer,
      borderRadius: BorderRadius.circular(14),
      child: InkWell(
        borderRadius: BorderRadius.circular(14),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                label,
                style: Theme.of(context).textTheme.labelSmall
                    ?.copyWith(color: scheme.onSurfaceVariant),
              ),
              Row(
                children: [
                  Expanded(
                    child: Text(
                      value,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: Theme.of(context).textTheme.titleMedium,
                    ),
                  ),
                  Icon(
                    Icons.keyboard_arrow_down_rounded,
                    size: 20,
                    color: scheme.onSurfaceVariant,
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _ModeChip extends StatelessWidget {
  const _ModeChip({
    required this.label,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return FilterChip(
      selected: selected,
      onSelected: (_) => onTap(),
      label: Text(label),
      showCheckmark: true,
    );
  }
}

class _Gap extends StatelessWidget {
  const _Gap(this.height);
  final double height;

  @override
  Widget build(BuildContext context) => SizedBox(height: height);
}
