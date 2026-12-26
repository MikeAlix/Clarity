import 'dart:async';
import 'dart:convert';
import 'dart:math';

import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';

import 'backup_codec.dart';
import 'models.dart';
import 'reminder_math.dart';
import 'storage.dart';
import 'web_notifications.dart';

const String appVersion = '3.0.0';

class AppController extends ChangeNotifier with WidgetsBindingObserver {
  final AppStorage _storage = AppStorage();

  TrackerData data = const TrackerData();
  AppSettings settings = const AppSettings();
  bool onboardingShown = false;
  bool initialized = false;
  bool notificationsAllowed = false;
  Map<String, int> nextTriggers = const {};

  CheckIn? _lastDeleted;
  final List<String> _promptQueue = [];
  Timer? _webTimer;
  bool _reloading = false;

  bool get isNativeAndroid =>
      !kIsWeb && defaultTargetPlatform == TargetPlatform.android;

  List<Habit> get habits => data.habits;
  List<CheckIn> get checkIns => data.checkIns;

  Habit? habitById(String? id) {
    if (id == null) return null;
    for (final habit in data.habits) {
      if (habit.id == id) return habit;
    }
    return null;
  }

  Habit? get currentPromptHabit {
    while (_promptQueue.isNotEmpty && habitById(_promptQueue.first) == null) {
      _promptQueue.removeAt(0);
    }
    return habitById(_promptQueue.firstOrNull);
  }

  Future<void> initialize() async {
    if (initialized) return;
    await _storage.setMethodCallHandler(_onNativeCall);
    WidgetsBinding.instance.addObserver(this);
    try {
      await _load(initial: true);
    } catch (_) {
      data = const TrackerData();
      settings = const AppSettings();
      onboardingShown = false;
    }
    try {
      notificationsAllowed = await _storage.notificationsEnabled();
      if (kIsWeb) {
        _recomputeWebSchedule();
        _armWebTimer();
      } else {
        nextTriggers = await _storage.syncReminders();
      }
    } catch (_) {
      notificationsAllowed = false;
    }
    initialized = true;
    notifyListeners();
  }

  Future<void> _load({bool initial = false}) async {
    final raw = initial
        ? await _storage.loadInitialState()
        : await _storage.loadState();
    if (raw == null || raw.trim().isEmpty) {
      data = const TrackerData();
      settings = const AppSettings();
      onboardingShown = false;
      return;
    }
    final decoded = jsonDecode(raw);
    if (decoded is! Map) throw const FormatException('Invalid state');
    final state = PersistedState.fromJson(Map<String, dynamic>.from(decoded));
    data = state.data;
    settings = state.settings;
    onboardingShown = state.onboardingShown;
    _lastDeleted = null;
    _promptQueue.clear();
  }

  Future<dynamic> _onNativeCall(MethodCall call) async {
    if (call.method == 'dataChanged' && initialized && !_reloading) {
      await _reloadFromNative();
    }
    return null;
  }

  Future<void> _reloadFromNative() async {
    if (_reloading || !isNativeAndroid) return;
    _reloading = true;
    try {
      await _load();
      notificationsAllowed = await _storage.notificationsEnabled();
      nextTriggers = await _storage.syncReminders();
      notifyListeners();
    } catch (_) {
      // Keep the current in-memory state if native storage is temporarily unavailable.
    } finally {
      _reloading = false;
    }
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state != AppLifecycleState.resumed || !initialized) return;
    if (isNativeAndroid) {
      _reloadFromNative();
    } else if (kIsWeb) {
      _refreshWebNotificationsPermission();
    }
  }

  Future<void> _refreshWebNotificationsPermission() async {
    final allowed = await _storage.notificationsEnabled();
    if (allowed != notificationsAllowed) {
      notificationsAllowed = allowed;
      notifyListeners();
    }
  }

  Future<bool> _persist({
    Set<String> resetTimerIds = const {},
    bool resetAll = false,
  }) async {
    try {
      final state = PersistedState(
        data: data,
        settings: settings,
        onboardingShown: onboardingShown,
      );
      final json = jsonEncode(state.toJson());
      if (kIsWeb) {
        await _storage.saveState(json);
        _recomputeWebSchedule(resetIds: resetTimerIds, resetAll: resetAll);
        _armWebTimer();
      } else {
        nextTriggers = await _storage.saveState(json);
      }
      notifyListeners();
      return true;
    } catch (_) {
      notifyListeners();
      return false;
    }
  }

  Future<bool> addHabit(
    String name,
    String question,
    ReminderConfig schedule,
  ) async {
    final trimmedName = name.trim();
    final trimmedQuestion = question.trim();
    if (trimmedName.isEmpty || trimmedQuestion.isEmpty) return false;
    if (trimmedName.length > maxNameLength ||
        trimmedQuestion.length > maxQuestionLength) {
      return false;
    }
    if (data.habits.length >= maxHabits) return false;
    final habit = Habit(
      id: newId(),
      name: trimmedName,
      question: trimmedQuestion,
      createdAt: DateTime.now().millisecondsSinceEpoch,
      schedule: schedule,
    );
    data = data.copyWith(habits: [...data.habits, habit]);
    return _persist(resetTimerIds: {habit.id});
  }

  Future<bool> updateHabit(
    String id,
    String name,
    String question,
    ReminderConfig schedule,
  ) async {
    final index = data.habits.indexWhere((h) => h.id == id);
    if (index < 0) return false;
    final trimmedName = name.trim();
    final trimmedQuestion = question.trim();
    if (trimmedName.isEmpty || trimmedQuestion.isEmpty) return false;
    final old = data.habits[index];
    final updated = old.copyWith(
      name: trimmedName,
      question: trimmedQuestion,
      schedule: schedule,
    );
    final nextHabits = [...data.habits]..[index] = updated;
    data = data.copyWith(habits: nextHabits);
    await _storage.cancelHabitNotification(id);
    return _persist(resetTimerIds: old.schedule == schedule ? const {} : {id});
  }

  Future<bool> deleteHabit(String id) async {
    if (data.habits.none((h) => h.id == id)) return false;
    data = data.copyWith(
      habits: data.habits.where((h) => h.id != id).toList(),
      checkIns: data.checkIns.where((c) => c.habitId != id).toList(),
    );
    _lastDeleted = null;
    _promptQueue.removeWhere((entry) => entry == id);
    await _storage.cancelHabitNotification(id);
    return _persist();
  }

  Future<bool> recordAnswer(String habitId, bool yes) async {
    if (habitById(habitId) == null) return false;
    final entry = CheckIn(
      id: newId(),
      habitId: habitId,
      timestamp: DateTime.now().millisecondsSinceEpoch,
      yes: yes,
    );
    final next = [...data.checkIns, entry]
      ..sort((a, b) => b.timestamp.compareTo(a.timestamp));
    data = data.copyWith(checkIns: next);
    await _storage.cancelHabitNotification(habitId);
    return _persist();
  }

  Future<bool> deleteCheckIn(String id) async {
    final target = data.checkIns.where((c) => c.id == id).firstOrNull;
    if (target == null) return false;
    data = data.copyWith(
      checkIns: data.checkIns.where((c) => c.id != id).toList(),
    );
    _lastDeleted = target;
    return _persist();
  }

  Future<void> undoDelete() async {
    final entry = _lastDeleted;
    if (entry == null) return;
    _lastDeleted = null;
    if (habitById(entry.habitId) == null) return;
    final next = [...data.checkIns, entry]
      ..sort((a, b) => b.timestamp.compareTo(a.timestamp));
    data = data.copyWith(checkIns: next);
    await _persist();
  }

  Future<bool> clearHistory() async {
    _lastDeleted = null;
    data = data.copyWith(checkIns: const []);
    return _persist();
  }

  Future<bool> setThemeMode(AppThemeMode mode) async {
    settings = settings.copyWith(themeMode: mode);
    return _persist();
  }

  Future<bool> setLanguage(AppLanguage language) async {
    settings = settings.copyWith(language: language);
    return _persist();
  }

  Future<bool> dismissOnboarding() async {
    onboardingShown = true;
    return _persist();
  }

  Future<void> refreshNotificationPermission() async {
    notificationsAllowed = await _storage.notificationsEnabled();
    notifyListeners();
  }

  Future<bool> requestNotificationPermission() async {
    final allowed = await _storage.requestNotificationPermission();
    notificationsAllowed = allowed;
    notifyListeners();
    return allowed;
  }

  Future<void> openAppSettings() => _storage.openAppSettings();

  Future<void> openNotificationSettings() =>
      _storage.openNotificationSettings();

  BackupData buildBackupData() => BackupData(
    exportedAt: DateTime.now().millisecondsSinceEpoch,
    habits: data.habits,
    checkIns: data.checkIns,
    settings: settings,
  );

  Future<bool> restoreBackup(BackupData backup) async {
    final sorted = [...backup.checkIns]
      ..sort((a, b) => b.timestamp.compareTo(a.timestamp));
    data = TrackerData(habits: backup.habits, checkIns: sorted);
    settings = backup.settings;
    _lastDeleted = null;
    _promptQueue.clear();
    return _persist(resetAll: true);
  }

  // Web timers keep the web app useful without a native scheduler. They only run while
  // this tab is alive; the Android build uses AlarmManager through the native bridge.
  void _recomputeWebSchedule({
    Set<String> resetIds = const {},
    bool resetAll = false,
  }) {
    if (!kIsWeb) return;
    final now = DateTime.now().millisecondsSinceEpoch;
    final previous = resetAll ? <String, int>{} : nextTriggers;
    final next = <String, int>{};
    for (final habit in data.habits) {
      if (!habit.schedule.enabled) continue;
      final existing = resetIds.contains(habit.id) ? null : previous[habit.id];
      if (habit.schedule.mode == ReminderMode.daily) {
        next[habit.id] = nextDailyTrigger(now, habit.schedule.dailyMinute);
      } else if (existing != null && existing > now) {
        next[habit.id] = existing;
      } else {
        next[habit.id] = nextTriggerTime(habit.schedule, now);
      }
    }
    nextTriggers = next;
  }

  void _armWebTimer() {
    _webTimer?.cancel();
    if (!kIsWeb || nextTriggers.isEmpty) return;
    final earliest = nextTriggers.values.reduce(min);
    final delay = earliest - DateTime.now().millisecondsSinceEpoch;
    _webTimer = Timer(Duration(milliseconds: max(100, delay)), _onWebTimer);
  }

  void _onWebTimer() {
    if (!kIsWeb) return;
    final now = DateTime.now().millisecondsSinceEpoch;
    final due = nextTriggers.entries
        .where((e) => e.value <= now + 500)
        .toList();
    for (final entry in due) {
      final habit = habitById(entry.key);
      if (habit == null || !habit.schedule.enabled) {
        nextTriggers.remove(entry.key);
        continue;
      }
      _promptQueue.add(habit.id);
      if (notificationsAllowed) showWebNotification(habit.name, habit.question);
      nextTriggers[habit.id] = nextTriggerTime(
        habit.schedule,
        now,
        afterFireAt: entry.value,
      );
    }
    _armWebTimer();
    if (due.isNotEmpty) notifyListeners();
  }

  Future<void> answerPrompt(bool yes) async {
    if (_promptQueue.isEmpty) return;
    final habitId = _promptQueue.removeAt(0);
    await recordAnswer(habitId, yes);
    notifyListeners();
  }

  void dismissPrompt() {
    if (_promptQueue.isEmpty) return;
    _promptQueue.removeAt(0);
    notifyListeners();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _webTimer?.cancel();
    super.dispose();
  }
}

extension _FirstOrNull<T> on Iterable<T> {
  T? get firstOrNull {
    final iterator = this.iterator;
    return iterator.moveNext() ? iterator.current : null;
  }

  bool none(bool Function(T) test) => !any(test);
}
