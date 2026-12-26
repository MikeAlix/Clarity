import 'package:flutter/foundation.dart';
import 'package:material_ui/material_ui.dart';

import '../app_controller.dart';
import '../dialogs.dart';
import '../l10n.dart';
import 'history_screen.dart';
import 'settings_screen.dart';
import 'today_screen.dart';

class RootShell extends StatefulWidget {
  const RootShell({super.key, required this.controller});
  final AppController controller;

  @override
  State<RootShell> createState() => _RootShellState();
}

class _RootShellState extends State<RootShell> {
  int _tab = 0;
  bool _onboardingShowing = false;
  bool _promptShowing = false;

  void _scheduleDialogs() {
    WidgetsBinding.instance.addPostFrameCallback((_) => _maybeShowDialogs());
  }

  Future<void> _maybeShowDialogs() async {
    if (!mounted) return;
    final c = widget.controller;
    if (!c.initialized) return;
    if (kIsWeb) {
      if (!c.onboardingShown && !_onboardingShowing) {
        _onboardingShowing = true;
        await c.dismissOnboarding();
        _onboardingShowing = false;
      }
    } else if (!c.onboardingShown && !_onboardingShowing) {
      _onboardingShowing = true;
      await showDialog<void>(
        context: context,
        builder: (dialogContext) => ReliabilityOnboardingDialog(
          onOpenSettings: () {
            Navigator.pop(dialogContext);
            c.openAppSettings();
          },
        ),
      );
      await c.dismissOnboarding();
      _onboardingShowing = false;
      if (mounted) _scheduleDialogs();
      return;
    }
    if (!mounted) return;
    final promptHabit = c.currentPromptHabit;
    if (promptHabit != null && !_promptShowing && c.onboardingShown) {
      _promptShowing = true;
      final answer = await showDialog<bool>(
        context: context,
        barrierDismissible: false,
        builder: (dialogContext) {
          final t = AppText.of(dialogContext);
          return AlertDialog(
            title: Text(t.webPromptTitle),
            content: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  promptHabit.name,
                  style: Theme.of(dialogContext).textTheme.titleMedium,
                ),
                const SizedBox(height: 6),
                Text(promptHabit.question),
              ],
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(dialogContext),
                child: Text(t.dismiss),
              ),
              TextButton(
                onPressed: () => Navigator.pop(dialogContext, false),
                child: Text(t.no),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(dialogContext, true),
                child: Text(t.yes),
              ),
            ],
          );
        },
      );
      if (answer == null) {
        c.dismissPrompt();
      } else {
        await c.answerPrompt(answer);
      }
      _promptShowing = false;
      if (mounted) _scheduleDialogs();
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = widget.controller;
    final t = AppText.of(context);
    _scheduleDialogs();
    return Scaffold(
      body: SafeArea(
        bottom: false,
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 720),
            child: IndexedStack(
              index: _tab,
              children: [
                TodayScreen(controller: c),
                HistoryScreen(controller: c),
                SettingsScreen(controller: c),
              ],
            ),
          ),
        ),
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _tab,
        onDestinationSelected: (index) => setState(() => _tab = index),
        destinations: [
          NavigationDestination(
            icon: const Icon(Icons.home_rounded),
            label: t.tabToday,
          ),
          NavigationDestination(
            icon: const Icon(Icons.calendar_today_rounded),
            label: t.tabHistory,
          ),
          NavigationDestination(
            icon: const Icon(Icons.settings_rounded),
            label: t.tabSettings,
          ),
        ],
      ),
    );
  }
}
