import 'dart:math';

const int maxHabits = 100;
const int maxNameLength = 60;
const int maxQuestionLength = 200;
const int maxIdLength = 128;
const int maxCheckIns = 25000;
const int maxBackupBytes = 16 * 1024 * 1024;
const int maxTimestamp = 4102444800000; // 2100-01-01T00:00:00Z

String newId() {
  final random = Random.secure();
  final bytes = List<int>.generate(16, (_) => random.nextInt(256));
  bytes[6] = (bytes[6] & 0x0f) | 0x40;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  String h(int from, int to) => bytes
      .sublist(from, to)
      .map((b) => b.toRadixString(16).padLeft(2, '0'))
      .join();
  return '${h(0, 4)}-${h(4, 6)}-${h(6, 8)}-${h(8, 10)}-${h(10, 16)}';
}

enum AppThemeMode {
  system('system'),
  light('light'),
  dark('dark');

  const AppThemeMode(this.key);
  final String key;

  static AppThemeMode fromKey(Object? value) =>
      values.firstWhere((e) => e.key == value, orElse: () => system);
}

enum AppLanguage {
  system('system'),
  russian('ru'),
  english('en');

  const AppLanguage(this.tag);
  final String tag;

  static AppLanguage fromTag(Object? value) =>
      values.firstWhere((e) => e.tag == value, orElse: () => system);
}

enum ReminderMode { daily, fixed, random }

enum HistoryFilter { all, yes, no }

class AppSettings {
  const AppSettings({
    this.themeMode = AppThemeMode.system,
    this.language = AppLanguage.system,
  });

  final AppThemeMode themeMode;
  final AppLanguage language;

  AppSettings copyWith({AppThemeMode? themeMode, AppLanguage? language}) =>
      AppSettings(
        themeMode: themeMode ?? this.themeMode,
        language: language ?? this.language,
      );

  Map<String, dynamic> toJson() => {
    'themeMode': themeMode.key,
    'language': language.tag,
  };

  factory AppSettings.fromJson(Map<String, dynamic> json) => AppSettings(
    themeMode: AppThemeMode.fromKey(json['themeMode']),
    language: AppLanguage.fromTag(json['language']),
  );

  @override
  bool operator ==(Object other) =>
      other is AppSettings &&
      other.themeMode == themeMode &&
      other.language == language;

  @override
  int get hashCode => Object.hash(themeMode, language);
}

class ReminderConfig {
  const ReminderConfig({
    this.enabled = true,
    this.mode = ReminderMode.daily,
    this.intervalMinutes = 60,
    this.minIntervalMinutes = 30,
    this.maxIntervalMinutes = 120,
    this.windowStartMinute = 8 * 60,
    this.windowEndMinute = 23 * 60,
    this.dailyMinute = 9 * 60,
  });

  final bool enabled;
  final ReminderMode mode;
  final int intervalMinutes;
  final int minIntervalMinutes;
  final int maxIntervalMinutes;
  final int windowStartMinute;
  final int windowEndMinute;
  final int dailyMinute;

  ReminderConfig copyWith({
    bool? enabled,
    ReminderMode? mode,
    int? intervalMinutes,
    int? minIntervalMinutes,
    int? maxIntervalMinutes,
    int? windowStartMinute,
    int? windowEndMinute,
    int? dailyMinute,
  }) => ReminderConfig(
    enabled: enabled ?? this.enabled,
    mode: mode ?? this.mode,
    intervalMinutes: intervalMinutes ?? this.intervalMinutes,
    minIntervalMinutes: minIntervalMinutes ?? this.minIntervalMinutes,
    maxIntervalMinutes: maxIntervalMinutes ?? this.maxIntervalMinutes,
    windowStartMinute: windowStartMinute ?? this.windowStartMinute,
    windowEndMinute: windowEndMinute ?? this.windowEndMinute,
    dailyMinute: dailyMinute ?? this.dailyMinute,
  );

  Map<String, dynamic> toJson() => {
    'enabled': enabled,
    'mode': mode.name.toUpperCase(),
    'intervalMinutes': intervalMinutes,
    'randomMinMinutes': minIntervalMinutes,
    'randomMaxMinutes': maxIntervalMinutes,
    'windowStartMinute': windowStartMinute,
    'windowEndMinute': windowEndMinute,
    'dailyMinute': dailyMinute,
  };

  factory ReminderConfig.fromJson(Map<String, dynamic> json) {
    final rawMode = json['mode']?.toString().toLowerCase();
    return ReminderConfig(
      enabled: json['enabled'] is bool ? json['enabled'] as bool : true,
      mode: ReminderMode.values.firstWhere(
        (e) => e.name == rawMode,
        orElse: () => ReminderMode.daily,
      ),
      intervalMinutes: _asInt(json['intervalMinutes'], 60),
      minIntervalMinutes: _asInt(json['randomMinMinutes'], 30),
      maxIntervalMinutes: _asInt(json['randomMaxMinutes'], 120),
      windowStartMinute: _asInt(json['windowStartMinute'], 8 * 60),
      windowEndMinute: _asInt(json['windowEndMinute'], 23 * 60),
      dailyMinute: _asInt(json['dailyMinute'], 9 * 60),
    );
  }

  @override
  bool operator ==(Object other) =>
      other is ReminderConfig &&
      other.enabled == enabled &&
      other.mode == mode &&
      other.intervalMinutes == intervalMinutes &&
      other.minIntervalMinutes == minIntervalMinutes &&
      other.maxIntervalMinutes == maxIntervalMinutes &&
      other.windowStartMinute == windowStartMinute &&
      other.windowEndMinute == windowEndMinute &&
      other.dailyMinute == dailyMinute;

  @override
  int get hashCode => Object.hash(
    enabled,
    mode,
    intervalMinutes,
    minIntervalMinutes,
    maxIntervalMinutes,
    windowStartMinute,
    windowEndMinute,
    dailyMinute,
  );
}

class Habit {
  const Habit({
    required this.id,
    required this.name,
    required this.question,
    required this.createdAt,
    this.schedule = const ReminderConfig(),
  });

  final String id;
  final String name;
  final String question;
  final int createdAt;
  final ReminderConfig schedule;

  Habit copyWith({String? name, String? question, ReminderConfig? schedule}) =>
      Habit(
        id: id,
        name: name ?? this.name,
        question: question ?? this.question,
        createdAt: createdAt,
        schedule: schedule ?? this.schedule,
      );

  Map<String, dynamic> toJson() => {
    'id': id,
    'name': name,
    'question': question,
    'createdAt': createdAt,
    'schedule': schedule.toJson(),
  };

  factory Habit.fromJson(Map<String, dynamic> json) {
    final rawSchedule = json['schedule'];
    return Habit(
      id: json['id'] as String,
      name: json['name'] as String,
      question: json['question'] as String,
      createdAt: _asInt(json['createdAt'], 0),
      schedule: rawSchedule is Map
          ? ReminderConfig.fromJson(Map<String, dynamic>.from(rawSchedule))
          : const ReminderConfig(),
    );
  }

  @override
  bool operator ==(Object other) =>
      other is Habit &&
      other.id == id &&
      other.name == name &&
      other.question == question &&
      other.createdAt == createdAt &&
      other.schedule == schedule;

  @override
  int get hashCode => Object.hash(id, name, question, createdAt, schedule);
}

class CheckIn {
  const CheckIn({
    required this.id,
    required this.habitId,
    required this.timestamp,
    required this.yes,
  });

  final String id;
  final String habitId;
  final int timestamp;
  final bool yes;

  Map<String, dynamic> toJson() => {
    'id': id,
    'habitId': habitId,
    'timestamp': timestamp,
    'yes': yes,
  };

  factory CheckIn.fromJson(Map<String, dynamic> json) => CheckIn(
    id: json['id'] as String,
    habitId: json['habitId'] as String,
    timestamp: _asInt(json['timestamp'], 0),
    yes: json['yes'] is bool ? json['yes'] as bool : true,
  );

  @override
  bool operator ==(Object other) =>
      other is CheckIn &&
      other.id == id &&
      other.habitId == habitId &&
      other.timestamp == timestamp &&
      other.yes == yes;

  @override
  int get hashCode => Object.hash(id, habitId, timestamp, yes);
}

class TrackerData {
  const TrackerData({this.habits = const [], this.checkIns = const []});

  final List<Habit> habits;
  final List<CheckIn> checkIns;

  TrackerData copyWith({List<Habit>? habits, List<CheckIn>? checkIns}) =>
      TrackerData(
        habits: habits ?? this.habits,
        checkIns: checkIns ?? this.checkIns,
      );

  Map<String, dynamic> toJson() => {
    'version': 3,
    'habits': habits.map((e) => e.toJson()).toList(),
    'checkIns': checkIns.map((e) => e.toJson()).toList(),
  };

  factory TrackerData.fromJson(Map<String, dynamic> json) {
    final rawHabits = json['habits'];
    final rawCheckIns = json['checkIns'];
    final habits = rawHabits is List
        ? rawHabits
              .whereType<Map>()
              .map((e) => Habit.fromJson(Map<String, dynamic>.from(e)))
              .toList()
        : <Habit>[];
    final habitIds = habits.map((e) => e.id).toSet();
    final checkIns = rawCheckIns is List
        ? rawCheckIns
              .whereType<Map>()
              .map((e) => CheckIn.fromJson(Map<String, dynamic>.from(e)))
              .where((e) => habitIds.contains(e.habitId))
              .toList()
        : <CheckIn>[];
    checkIns.sort((a, b) => b.timestamp.compareTo(a.timestamp));
    return TrackerData(habits: habits, checkIns: checkIns);
  }
}

class PersistedState {
  const PersistedState({
    this.data = const TrackerData(),
    this.settings = const AppSettings(),
    this.onboardingShown = false,
  });

  final TrackerData data;
  final AppSettings settings;
  final bool onboardingShown;

  Map<String, dynamic> toJson() => {
    'version': 1,
    'habits': data.habits.map((e) => e.toJson()).toList(),
    'checkIns': data.checkIns.map((e) => e.toJson()).toList(),
    'settings': settings.toJson(),
    'onboardingShown': onboardingShown,
  };

  factory PersistedState.fromJson(Map<String, dynamic> json) {
    final rawSettings = json['settings'];
    return PersistedState(
      data: TrackerData.fromJson(json),
      settings: rawSettings is Map
          ? AppSettings.fromJson(Map<String, dynamic>.from(rawSettings))
          : const AppSettings(),
      onboardingShown: json['onboardingShown'] == true,
    );
  }
}

int _asInt(Object? value, int fallback) {
  if (value is int) return value;
  if (value is num && value.isFinite) return value.toInt();
  return fallback;
}
