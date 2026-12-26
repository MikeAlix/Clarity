import 'package:material_ui/material_ui.dart';
import 'package:flutter/foundation.dart';

import '../app_controller.dart';
import '../dialogs.dart';
import '../formatting.dart';
import '../l10n.dart';
import '../models.dart';
import '../stats.dart';
import '../widgets.dart';

class TodayScreen extends StatelessWidget {
  const TodayScreen({super.key, required this.controller});
  final AppController controller;

  @override
  Widget build(BuildContext context) {
    final t = AppText.of(context);
    final scheme = Theme.of(context).colorScheme;
    final now = DateTime.now();
    final hour = now.hour;
    final greeting = hour >= 5 && hour <= 11
        ? t.greetingMorning
        : hour >= 12 && hour <= 17
        ? t.greetingDay
        : hour >= 18 && hour <= 22
        ? t.greetingEvening
        : t.greetingNight;
    final today = DateTime(now.year, now.month, now.day);
    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 12, 20, 28),
      children: [
        Row(
          children: [
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    greeting,
                    style: Theme.of(context).textTheme.headlineMedium
                        ?.copyWith(fontWeight: FontWeight.bold),
                  ),
                  const SizedBox(height: 4),
                  Text(
                    formatFullDate(context, today),
                    style: Theme.of(context).textTheme.bodyMedium
                        ?.copyWith(color: scheme.onSurfaceVariant),
                  ),
                ],
              ),
            ),
            Icon(Icons.check_circle_rounded, size: 40, color: scheme.primary),
          ],
        ),
        const SizedBox(height: 16),
        if (!controller.notificationsAllowed) ...[
          NotificationPermissionCard(
            onAllow: () => controller.requestNotificationPermission(),
            onOpenSettings: kIsWeb
                ? null
                : () => controller.openNotificationSettings(),
          ),
          const SizedBox(height: 16),
        ],
        Row(
          children: [
            Expanded(
              child: Text(
                t.myHabits,
                style: Theme.of(context).textTheme.titleLarge,
              ),
            ),
            TextButton.icon(
              onPressed: () => _openEditor(context, controller, null),
              icon: const Icon(Icons.add_rounded, size: 18),
              label: Text(t.addHabit),
            ),
          ],
        ),
        const SizedBox(height: 4),
        if (controller.habits.isEmpty)
          ClarityCard(
            child: Column(
              children: [
                EmptyHint(
                  icon: Icons.add_circle_outline_rounded,
                  title: t.habitsEmptyTitle,
                  text: t.habitsEmptyText,
                ),
                const SizedBox(height: 16),
                FilledButton(
                  onPressed: () => _openEditor(context, controller, null),
                  child: Text(t.addFirstHabit),
                ),
              ],
            ),
          )
        else ...[
          for (final habit in controller.habits) ...[
            HabitCard(controller: controller, habit: habit, today: today),
            const SizedBox(height: 14),
          ],
        ],
      ],
    );
  }
}

class HabitCard extends StatelessWidget {
  const HabitCard({
    super.key,
    required this.controller,
    required this.habit,
    required this.today,
  });

  final AppController controller;
  final Habit habit;
  final DateTime today;

  @override
  Widget build(BuildContext context) {
    final t = AppText.of(context);
    final scheme = Theme.of(context).colorScheme;
    final entries = controller.checkIns
        .where((c) => c.habitId == habit.id)
        .toList();
    final stats = statsFor(entries, today);
    final nextAt = controller.nextTriggers[habit.id];
    final nextText = habit.schedule.enabled && nextAt != null
        ? t.scheduleNextText(
            capitalizeFirst(nextTriggerText(context, nextAt, today)),
          )
        : null;
    return ClarityCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                child: Padding(
                  padding: const EdgeInsets.only(top: 8),
                  child: Text(
                    habit.name,
                    style: Theme.of(context).textTheme.titleLarge,
                  ),
                ),
              ),
              IconButton(
                tooltip: t.editHabitDesc,
                onPressed: () => _openEditor(context, controller, habit),
                icon: Icon(Icons.edit_rounded, color: scheme.onSurfaceVariant),
              ),
              IconButton(
                tooltip: t.deleteHabitDesc,
                onPressed: () => _confirmDelete(context, controller, habit),
                icon: Icon(
                  Icons.delete_outline_rounded,
                  color: scheme.onSurfaceVariant,
                ),
              ),
            ],
          ),
          const SizedBox(height: 2),
          Text(habit.question, style: Theme.of(context).textTheme.bodyLarge),
          const SizedBox(height: 10),
          Text(
            t.scheduleSummary(habit.schedule),
            style: Theme.of(context).textTheme.labelMedium?.copyWith(
              color: habit.schedule.enabled
                  ? scheme.primary
                  : scheme.onSurfaceVariant,
            ),
          ),
          if (nextText != null) ...[
            const SizedBox(height: 2),
            Text(
              nextText,
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: scheme.onSurfaceVariant),
            ),
          ],
          const SizedBox(height: 8),
          Text(
            stats.last7Total > 0
                ? t.last7Yes(stats.last7Percent ?? 0)
                : t.last7NoData,
            style: Theme.of(context).textTheme.bodySmall
                ?.copyWith(color: scheme.onSurfaceVariant),
          ),
          const SizedBox(height: 16),
          Row(
            children: [
              Expanded(
                child: FilledButton(
                  onPressed: () => _answer(context, controller, habit, true),
                  style: FilledButton.styleFrom(
                    minimumSize: const Size.fromHeight(48),
                  ),
                  child: Text(t.yes, maxLines: 1),
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: OutlinedButton(
                  onPressed: () => _answer(context, controller, habit, false),
                  style: OutlinedButton.styleFrom(
                    minimumSize: const Size.fromHeight(48),
                  ),
                  child: Text(t.no, maxLines: 1),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

Future<void> _openEditor(
  BuildContext context,
  AppController controller,
  Habit? habit,
) async {
  final result = await showDialog<HabitFormResult>(
    context: context,
    builder: (_) => HabitEditorDialog(habit: habit),
  );
  if (result == null || !context.mounted) return;
  final saved = habit == null
      ? await controller.addHabit(result.name, result.question, result.schedule)
      : await controller.updateHabit(
          habit.id,
          result.name,
          result.question,
          result.schedule,
        );
  if (!context.mounted) return;
  if (!saved) {
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(AppText.of(context).habitSaveFailed)),
    );
  }
}

Future<void> _confirmDelete(
  BuildContext context,
  AppController controller,
  Habit habit,
) async {
  final t = AppText.of(context);
  final confirmed = await showDialog<bool>(
    context: context,
    builder: (dialogContext) => AlertDialog(
      title: Text(t.deleteHabitTitle(habit.name)),
      content: Text(t.deleteHabitText),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(dialogContext, false),
          child: Text(t.cancel),
        ),
        TextButton(
          onPressed: () => Navigator.pop(dialogContext, true),
          style: TextButton.styleFrom(
            foregroundColor: Theme.of(dialogContext).colorScheme.error,
          ),
          child: Text(t.delete),
        ),
      ],
    ),
  );
  if (confirmed != true || !context.mounted) return;
  final deleted = await controller.deleteHabit(habit.id);
  if (deleted && context.mounted) {
    ScaffoldMessenger.of(
      context,
    ).showSnackBar(SnackBar(content: Text(AppText.of(context).habitDeleted)));
  }
}

Future<void> _answer(
  BuildContext context,
  AppController controller,
  Habit habit,
  bool yes,
) async {
  final t = AppText.of(context);
  await controller.recordAnswer(habit.id, yes);
  if (!context.mounted) return;
  ScaffoldMessenger.of(context).showSnackBar(
    SnackBar(content: Text(yes ? t.answerRecordedYes : t.answerRecordedNo)),
  );
}
