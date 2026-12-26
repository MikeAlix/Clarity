import 'dart:convert';

import 'package:file_picker/file_picker.dart';
import 'package:flutter/foundation.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../app_controller.dart';
import '../backup_codec.dart';
import '../dialogs.dart';
import '../formatting.dart';
import '../l10n.dart';
import '../models.dart';
import '../widgets.dart';

class SettingsScreen extends StatefulWidget {
  const SettingsScreen({super.key, required this.controller});
  final AppController controller;

  @override
  State<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends State<SettingsScreen> {
  bool _backupBusy = false;

  @override
  Widget build(BuildContext context) {
    final controller = widget.controller;
    final t = AppText.of(context);
    final scheme = Theme.of(context).colorScheme;
    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 12, 20, 28),
      children: [
        ScreenHeader(title: t.settingsTitle, subtitle: t.settingsSubtitle),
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
        ClarityCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                t.timersTitle,
                style: Theme.of(context).textTheme.titleLarge,
              ),
              const SizedBox(height: 4),
              Text(
                t.timersText,
                style: TextStyle(color: scheme.onSurfaceVariant),
              ),
              if (kIsWeb) ...[
                const SizedBox(height: 8),
                Text(
                  t.webRemindersNote,
                  style: Theme.of(context).textTheme.bodySmall
                      ?.copyWith(color: scheme.tertiary),
                ),
              ],
            ],
          ),
        ),
        const SizedBox(height: 16),
        if (!kIsWeb) ...[
          ReliabilityCard(onOpenSettings: () => controller.openAppSettings()),
          const SizedBox(height: 16),
        ],
        ClarityCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                t.appearanceTitle,
                style: Theme.of(context).textTheme.titleLarge,
              ),
              const SizedBox(height: 8),
              Text(
                t.themeLabel,
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: scheme.onSurfaceVariant),
              ),
              const SizedBox(height: 8),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  for (final mode in AppThemeMode.values)
                    ChoiceChip(
                      label: Text(switch (mode) {
                        AppThemeMode.system => t.themeSystem,
                        AppThemeMode.light => t.themeLight,
                        AppThemeMode.dark => t.themeDark,
                      }),
                      selected: controller.settings.themeMode == mode,
                      onSelected: (_) => controller.setThemeMode(mode),
                    ),
                ],
              ),
              const SizedBox(height: 16),
              Text(
                t.languageLabel,
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: scheme.onSurfaceVariant),
              ),
              const SizedBox(height: 8),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  for (final language in AppLanguage.values)
                    ChoiceChip(
                      label: Text(switch (language) {
                        AppLanguage.system => t.languageSystem,
                        AppLanguage.russian => t.languageRussian,
                        AppLanguage.english => t.languageEnglish,
                      }),
                      selected: controller.settings.language == language,
                      onSelected: (_) => controller.setLanguage(language),
                    ),
                ],
              ),
            ],
          ),
        ),
        const SizedBox(height: 16),
        ClarityCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(t.dataTitle, style: Theme.of(context).textTheme.titleLarge),
              const SizedBox(height: 2),
              Text(
                t.dataSummary(t.checkInsCount(controller.checkIns.length)),
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: scheme.onSurfaceVariant),
              ),
              const SizedBox(height: 16),
              Text(
                t.backupTitle,
                style: Theme.of(context).textTheme.titleMedium,
              ),
              const SizedBox(height: 2),
              Text(
                t.backupText,
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: scheme.onSurfaceVariant),
              ),
              const SizedBox(height: 10),
              Row(
                children: [
                  Expanded(
                    child: FilledButton(
                      onPressed: _backupBusy
                          ? null
                          : () => _exportBackup(context),
                      child: Text(t.export),
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: OutlinedButton(
                      onPressed: _backupBusy
                          ? null
                          : () => _importBackup(context),
                      child: Text(t.importBackup),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 8),
              Text(
                t.backupWarning,
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: scheme.onSurfaceVariant),
              ),
              const SizedBox(height: 16),
              Divider(color: scheme.outlineVariant.withValues(alpha: 0.6)),
              const SizedBox(height: 8),
              OutlinedButton.icon(
                onPressed: controller.checkIns.isEmpty
                    ? null
                    : () => _clearHistory(context),
                icon: const Icon(Icons.delete_outline_rounded, size: 18),
                label: Text(t.clearHistory),
                style: OutlinedButton.styleFrom(
                  foregroundColor: scheme.error,
                  side: BorderSide(
                    color: controller.checkIns.isEmpty
                        ? scheme.outlineVariant
                        : scheme.error.withValues(alpha: 0.45),
                  ),
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 16),
        Padding(
          padding: const EdgeInsets.only(top: 2, bottom: 6),
          child: Text(
            t.footer(appVersion),
            textAlign: TextAlign.center,
            style: Theme.of(context).textTheme.bodySmall
                ?.copyWith(color: scheme.onSurfaceVariant),
          ),
        ),
      ],
    );
  }

  Future<void> _exportBackup(BuildContext context) async {
    if (_backupBusy) return;
    final t = AppText.of(context);
    final messenger = ScaffoldMessenger.of(context);
    setState(() => _backupBusy = true);
    try {
      final json = encodeBackup(widget.controller.buildBackupData());
      final name =
          'clarity-backup-${DateFormat('yyyy-MM-dd').format(DateTime.now())}.json';
      final uri = await FilePicker.saveFile(
        fileName: name,
        bytes: Uint8List.fromList(utf8.encode(json)),
        mimeType: 'application/json',
      );
      if (!mounted) return;
      if (uri != null) {
        messenger.showSnackBar(
          SnackBar(
            content: Text(
              t.backupExported(
                t.checkInsCount(widget.controller.checkIns.length),
              ),
            ),
          ),
        );
      }
    } catch (_) {
      messenger.showSnackBar(SnackBar(content: Text(t.backupExportFailed)));
    } finally {
      if (mounted) setState(() => _backupBusy = false);
    }
  }

  Future<void> _importBackup(BuildContext context) async {
    if (_backupBusy) return;
    final t = AppText.of(context);
    final messenger = ScaffoldMessenger.of(context);
    setState(() => _backupBusy = true);
    BackupData? backup;
    try {
      final picked = await FilePicker.pickFile(
        type: FileType.custom,
        allowedExtensions: const ['json'],
      );
      if (picked == null) return;
      final bytes = await picked.readAsBytes();
      if (bytes.length > maxBackupBytes) {
        throw BackupFormatException(BackupError.tooLarge);
      }
      backup = decodeBackup(utf8.decode(bytes));
    } on BackupFormatException catch (error) {
      messenger.showSnackBar(
        SnackBar(
          content: Text(_backupErrorText(t, error.error)),
          duration: const Duration(seconds: 7),
        ),
      );
    } catch (_) {
      messenger.showSnackBar(SnackBar(content: Text(t.backupReadFailed)));
    } finally {
      if (mounted) setState(() => _backupBusy = false);
    }
    if (backup == null || !context.mounted) return;
    final backupData = backup;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: Text(t.backupImportTitle),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              t.backupImportSummary(
                t.habitsCount(backupData.habits.length),
                t.checkInsCount(backupData.checkIns.length),
              ),
            ),
            const SizedBox(height: 8),
            Text(
              t.backupCreatedAt(
                backupDateText(dialogContext, backupData.exportedAt),
              ),
            ),
            const SizedBox(height: 12),
            Text(
              t.backupImportWarning,
              style: TextStyle(
                color: Theme.of(dialogContext).colorScheme.error,
              ),
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(dialogContext, false),
            child: Text(t.cancel),
          ),
          TextButton(
            onPressed: () => Navigator.pop(dialogContext, true),
            child: Text(t.backupImportConfirm),
          ),
        ],
      ),
    );
    if (confirmed != true) return;
    final restored = await widget.controller.restoreBackup(backupData);
    if (!mounted) return;
    messenger.showSnackBar(
      SnackBar(
        content: Text(restored ? t.backupImported : t.backupImportFailed),
      ),
    );
  }

  Future<void> _clearHistory(BuildContext context) async {
    final t = AppText.of(context);
    final messenger = ScaffoldMessenger.of(context);
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (_) => const ClearHistoryDialog(),
    );
    if (confirmed != true) return;
    if (await widget.controller.clearHistory() && mounted) {
      messenger.showSnackBar(SnackBar(content: Text(t.historyCleared)));
    }
  }

  String _backupErrorText(AppText t, BackupError error) {
    final key = switch (error) {
      BackupError.empty => BackupErrorKey.empty,
      BackupError.invalidJson => BackupErrorKey.invalidJson,
      BackupError.notBackup => BackupErrorKey.notBackup,
      BackupError.legacyVersion => BackupErrorKey.legacyVersion,
      BackupError.unsupportedVersion => BackupErrorKey.unsupportedVersion,
      BackupError.invalidData => BackupErrorKey.invalidData,
      BackupError.tooLarge => BackupErrorKey.tooLarge,
    };
    return t.backupError(key);
  }
}
