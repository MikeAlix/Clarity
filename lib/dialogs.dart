import 'package:material_ui/material_ui.dart';

import 'l10n.dart';
import 'models.dart';
import 'schedule_editor.dart';
import 'widgets.dart';

class HabitFormResult {
  const HabitFormResult({
    required this.name,
    required this.question,
    required this.schedule,
  });
  final String name;
  final String question;
  final ReminderConfig schedule;
}

class HabitEditorDialog extends StatefulWidget {
  const HabitEditorDialog({super.key, this.habit});
  final Habit? habit;

  @override
  State<HabitEditorDialog> createState() => _HabitEditorDialogState();
}

class _HabitEditorDialogState extends State<HabitEditorDialog> {
  late final TextEditingController _nameController;
  late final TextEditingController _questionController;
  late ReminderConfig _schedule;
  bool _submitted = false;

  @override
  void initState() {
    super.initState();
    _nameController = TextEditingController(text: widget.habit?.name ?? '');
    _questionController = TextEditingController(
      text: widget.habit?.question ?? '',
    );
    _schedule = widget.habit?.schedule ?? const ReminderConfig();
  }

  @override
  void dispose() {
    _nameController.dispose();
    _questionController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = AppText.of(context);
    final nameError = _submitted && _nameController.text.trim().isEmpty;
    final questionError = _submitted && _questionController.text.trim().isEmpty;
    return AlertDialog(
      title: Text(
        widget.habit == null ? t.habitDialogAddTitle : t.habitDialogEditTitle,
      ),
      content: SizedBox(
        width: double.maxFinite,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              TextField(
                controller: _nameController,
                maxLength: maxNameLength,
                textInputAction: TextInputAction.next,
                decoration: InputDecoration(
                  labelText: t.nameLabel,
                  hintText: t.nameHint,
                  errorText: nameError ? t.nameRequired : null,
                ),
              ),
              const SizedBox(height: 8),
              TextField(
                controller: _questionController,
                maxLength: maxQuestionLength,
                minLines: 2,
                maxLines: 4,
                decoration: InputDecoration(
                  labelText: t.questionLabel,
                  hintText: t.questionHint,
                  errorText: questionError ? t.questionRequired : null,
                ),
              ),
              const SizedBox(height: 4),
              Text(
                t.answerNote,
                style: Theme.of(context).textTheme.bodySmall?.copyWith(
                  color: Theme.of(context).colorScheme.onSurfaceVariant,
                ),
              ),
              const SizedBox(height: 12),
              HabitScheduleEditor(
                schedule: _schedule,
                onChanged: (value) => setState(() => _schedule = value),
              ),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: Text(t.cancel),
        ),
        FilledButton(
          onPressed: () {
            setState(() => _submitted = true);
            final name = _nameController.text.trim();
            final question = _questionController.text.trim();
            if (name.isEmpty || question.isEmpty) return;
            Navigator.pop(
              context,
              HabitFormResult(
                name: name,
                question: question,
                schedule: _schedule,
              ),
            );
          },
          child: Text(widget.habit == null ? t.add : t.save),
        ),
      ],
    );
  }
}

class ClearHistoryDialog extends StatelessWidget {
  const ClearHistoryDialog({super.key});

  @override
  Widget build(BuildContext context) {
    final t = AppText.of(context);
    return AlertDialog(
      title: Text(t.clearHistoryDialogTitle),
      content: Text(t.clearHistoryDialogText),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context, false),
          child: Text(t.cancel),
        ),
        TextButton(
          onPressed: () => Navigator.pop(context, true),
          style: TextButton.styleFrom(
            foregroundColor: Theme.of(context).colorScheme.error,
          ),
          child: Text(t.clear),
        ),
      ],
    );
  }
}

class OemHintsList extends StatelessWidget {
  const OemHintsList({super.key});

  @override
  Widget build(BuildContext context) {
    final t = AppText.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        _OemHint(title: 'Xiaomi / Redmi / POCO', text: t.oemXiaomi),
        _OemHint(title: 'Huawei / Honor', text: t.oemHuawei),
        _OemHint(title: 'Samsung', text: t.oemSamsung),
        _OemHint(title: 'OPPO / vivo / realme / OnePlus', text: t.oemOppo),
      ],
    );
  }
}

class _OemHint extends StatelessWidget {
  const _OemHint({required this.title, required this.text});
  final String title;
  final String text;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.only(bottom: 10),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            title,
            style: Theme.of(context).textTheme.titleSmall
                ?.copyWith(color: scheme.primary),
          ),
          Text(
            text,
            style: Theme.of(context).textTheme.bodySmall
                ?.copyWith(color: scheme.onSurfaceVariant),
          ),
        ],
      ),
    );
  }
}

class ReliabilityOnboardingDialog extends StatelessWidget {
  const ReliabilityOnboardingDialog({super.key, required this.onOpenSettings});

  final VoidCallback onOpenSettings;

  @override
  Widget build(BuildContext context) {
    final t = AppText.of(context);
    final scheme = Theme.of(context).colorScheme;
    return AlertDialog(
      icon: Icon(Icons.notifications_rounded, color: scheme.primary),
      title: Text(t.reliabilityTitle),
      content: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(t.reliabilityIntro),
            const SizedBox(height: 12),
            Text(
              t.reliabilityStepsHeading,
              style: Theme.of(context).textTheme.titleSmall,
            ),
            const SizedBox(height: 4),
            Text(
              t.reliabilitySteps,
              style: TextStyle(color: scheme.onSurfaceVariant),
            ),
            const SizedBox(height: 12),
            Text(
              t.reliabilityPathsHeading,
              style: Theme.of(context).textTheme.titleSmall,
            ),
            const SizedBox(height: 8),
            const OemHintsList(),
            const SizedBox(height: 4),
            Text(
              t.reliabilityPathsNote,
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: scheme.onSurfaceVariant),
            ),
          ],
        ),
      ),
      actions: [
        TextButton(onPressed: onOpenSettings, child: Text(t.settings)),
        FilledButton(
          onPressed: () => Navigator.pop(context),
          child: Text(t.gotIt),
        ),
      ],
    );
  }
}

class ReliabilityCard extends StatelessWidget {
  const ReliabilityCard({super.key, required this.onOpenSettings});
  final VoidCallback onOpenSettings;

  @override
  Widget build(BuildContext context) {
    final t = AppText.of(context);
    final scheme = Theme.of(context).colorScheme;
    return ClarityCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Icon(
                Icons.notifications_rounded,
                color: scheme.primary,
                size: 22,
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  t.reliabilityTitle,
                  style: Theme.of(context).textTheme.titleLarge,
                ),
              ),
            ],
          ),
          const SizedBox(height: 8),
          Text(
            t.reliabilityCardIntro,
            style: TextStyle(color: scheme.onSurfaceVariant),
          ),
          const SizedBox(height: 12),
          const OemHintsList(),
          Text(
            t.reliabilityCardNote,
            style: Theme.of(context).textTheme.bodySmall
                ?.copyWith(color: scheme.onSurfaceVariant),
          ),
          const SizedBox(height: 12),
          OutlinedButton.icon(
            onPressed: onOpenSettings,
            icon: const Icon(Icons.settings_rounded, size: 18),
            label: Text(t.openAppSettings),
            style: OutlinedButton.styleFrom(
              minimumSize: const Size.fromHeight(44),
            ),
          ),
        ],
      ),
    );
  }
}
