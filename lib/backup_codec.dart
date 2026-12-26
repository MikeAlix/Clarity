import 'dart:convert';

import 'models.dart';
import 'reminder_math.dart';

enum BackupError {
  empty,
  invalidJson,
  notBackup,
  legacyVersion,
  unsupportedVersion,
  invalidData,
  tooLarge,
}

class BackupFormatException implements Exception {
  BackupFormatException(this.error);
  final BackupError error;
  @override
  String toString() => 'BackupFormatException(${error.name})';
}

class BackupData {
  const BackupData({
    required this.exportedAt,
    required this.habits,
    required this.checkIns,
    required this.settings,
  });

  final int exportedAt;
  final List<Habit> habits;
  final List<CheckIn> checkIns;
  final AppSettings settings;
}

const String backupFormatName = 'clarity-backup';
const int backupVersion = 4;

String encodeBackup(BackupData data) {
  final root = {
    'format': backupFormatName,
    'version': backupVersion,
    'exportedAt': data.exportedAt,
    'habits': data.habits.map((e) => e.toJson()).toList(),
    'checkIns': data.checkIns.map((e) => e.toJson()).toList(),
    'settings': {
      'themeMode': data.settings.themeMode.key,
      'language': data.settings.language.tag,
    },
  };
  return '${const JsonEncoder.withIndent('  ').convert(root)}\n';
}

BackupData decodeBackup(String raw) {
  if (utf8.encode(raw).length > maxBackupBytes) {
    throw BackupFormatException(BackupError.tooLarge);
  }
  final text = raw.replaceFirst('\uFEFF', '').trim();
  if (text.isEmpty) throw BackupFormatException(BackupError.empty);
  dynamic decoded;
  try {
    decoded = jsonDecode(text);
  } catch (_) {
    throw BackupFormatException(BackupError.invalidJson);
  }
  if (decoded is! Map) throw BackupFormatException(BackupError.invalidJson);
  final root = Map<String, dynamic>.from(decoded);
  if (root['format'] != backupFormatName) {
    throw BackupFormatException(BackupError.notBackup);
  }
  final version = _numberField(root, 'version');
  switch (version) {
    case 1:
      throw BackupFormatException(BackupError.legacyVersion);
    case 2:
      return _decodeV2(root);
    case 3:
    case 4:
      return _decodeModern(root);
    default:
      throw BackupFormatException(BackupError.unsupportedVersion);
  }
}

BackupData _decodeModern(Map<String, dynamic> root) {
  final exportedAt = _numberField(
    root,
    'exportedAt',
    min: 1,
    max: maxTimestamp,
  );
  final habits = _decodeHabits(root['habits']);
  final checkIns = _decodeCheckIns(
    root['checkIns'],
    habits.map((e) => e.id).toSet(),
  );
  final settingsJson = root['settings'];
  if (settingsJson is! Map) {
    throw BackupFormatException(BackupError.invalidData);
  }
  final settingsMap = Map<String, dynamic>.from(settingsJson);
  final settings = AppSettings(
    themeMode: _theme(settingsMap),
    language: _language(settingsMap),
  );
  return BackupData(
    exportedAt: exportedAt,
    habits: habits,
    checkIns: checkIns,
    settings: settings,
  );
}

BackupData _decodeV2(Map<String, dynamic> root) {
  final exportedAt = _numberField(
    root,
    'exportedAt',
    min: 1,
    max: maxTimestamp,
  );
  final settingsJson = root['settings'];
  if (settingsJson is! Map) {
    throw BackupFormatException(BackupError.invalidData);
  }
  final settingsMap = Map<String, dynamic>.from(settingsJson);
  final legacy = _decodeLegacyReminder(settingsMap);
  final habits = _decodeHabits(root['habits'], fallbackSchedule: legacy);
  final checkIns = _decodeCheckIns(
    root['checkIns'],
    habits.map((e) => e.id).toSet(),
  );
  final settings = AppSettings(
    themeMode: _theme(settingsMap),
    language: _language(settingsMap),
  );
  return BackupData(
    exportedAt: exportedAt,
    habits: habits,
    checkIns: checkIns,
    settings: settings,
  );
}

List<Habit> _decodeHabits(Object? value, {ReminderConfig? fallbackSchedule}) {
  if (value is! List || value.length > maxHabits) {
    throw BackupFormatException(BackupError.invalidData);
  }
  final seenIds = <String>{};
  final habits = <Habit>[];
  for (final raw in value) {
    if (raw is! Map) throw BackupFormatException(BackupError.invalidData);
    final item = Map<String, dynamic>.from(raw);
    final id = _stringField(item, 'id');
    if (!_validId(id) || !seenIds.add(id)) {
      throw BackupFormatException(BackupError.invalidData);
    }
    final name = _stringField(item, 'name');
    final question = _stringField(item, 'question');
    if (!_validText(name, maxNameLength) ||
        !_validText(question, maxQuestionLength)) {
      throw BackupFormatException(BackupError.invalidData);
    }
    final createdAt = _numberField(
      item,
      'createdAt',
      min: 1,
      max: maxTimestamp,
    );
    final rawSchedule = item['schedule'];
    final ReminderConfig schedule;
    if (rawSchedule is Map) {
      schedule = _decodeSchedule(Map<String, dynamic>.from(rawSchedule));
    } else if (fallbackSchedule != null) {
      schedule = fallbackSchedule;
    } else {
      throw BackupFormatException(BackupError.invalidData);
    }
    habits.add(
      Habit(
        id: id,
        name: name,
        question: question,
        createdAt: createdAt,
        schedule: schedule,
      ),
    );
  }
  return habits;
}

List<CheckIn> _decodeCheckIns(Object? value, Set<String> habitIds) {
  if (value is! List || value.length > maxCheckIns) {
    throw BackupFormatException(BackupError.invalidData);
  }
  final seenIds = <String>{};
  final checkIns = <CheckIn>[];
  for (final raw in value) {
    if (raw is! Map) throw BackupFormatException(BackupError.invalidData);
    final item = Map<String, dynamic>.from(raw);
    final id = _stringField(item, 'id');
    final habitId = _stringField(item, 'habitId');
    if (!_validId(id) ||
        !_validId(habitId) ||
        !habitIds.contains(habitId) ||
        !seenIds.add(id)) {
      throw BackupFormatException(BackupError.invalidData);
    }
    final timestamp = _numberField(
      item,
      'timestamp',
      min: 1,
      max: maxTimestamp,
    );
    final yes = item['yes'];
    if (yes is! bool) throw BackupFormatException(BackupError.invalidData);
    checkIns.add(
      CheckIn(id: id, habitId: habitId, timestamp: timestamp, yes: yes),
    );
  }
  return checkIns;
}

ReminderConfig _decodeSchedule(Map<String, dynamic> json) {
  final mode = _modeField(json, 'mode');
  final interval = _numberField(json, 'intervalMinutes');
  final randomMin = _numberField(json, 'randomMinMinutes');
  final randomMax = _numberField(json, 'randomMaxMinutes');
  final windowStart = _numberField(json, 'windowStartMinute');
  final windowEnd = _numberField(json, 'windowEndMinute');
  final daily = _numberField(json, 'dailyMinute');
  final enabled = json['enabled'];
  if (enabled is! bool) throw BackupFormatException(BackupError.invalidData);
  if (!fixedIntervals.contains(interval)) {
    throw BackupFormatException(BackupError.invalidData);
  }
  if (!randomMinOptions.contains(randomMin) ||
      !randomMaxOptions.contains(randomMax)) {
    throw BackupFormatException(BackupError.invalidData);
  }
  if (randomMin >= randomMax) {
    throw BackupFormatException(BackupError.invalidData);
  }
  if (windowStart < 0 ||
      windowStart > 1439 ||
      windowEnd < 0 ||
      windowEnd > 1439) {
    throw BackupFormatException(BackupError.invalidData);
  }
  if (daily < 0 || daily > 1439) {
    throw BackupFormatException(BackupError.invalidData);
  }
  return ReminderConfig(
    enabled: enabled,
    mode: mode,
    intervalMinutes: interval,
    minIntervalMinutes: randomMin,
    maxIntervalMinutes: randomMax,
    windowStartMinute: windowStart,
    windowEndMinute: windowEnd,
    dailyMinute: daily,
  );
}

ReminderConfig _decodeLegacyReminder(Map<String, dynamic> json) {
  final enabled = json['remindersEnabled'];
  if (enabled is! bool) throw BackupFormatException(BackupError.invalidData);
  final mode = _modeField(json, 'reminderMode');
  if (mode == ReminderMode.daily) {
    throw BackupFormatException(BackupError.invalidData);
  }
  final interval = _numberField(json, 'intervalMinutes');
  final randomMin = _numberField(json, 'randomMinMinutes');
  final randomMax = _numberField(json, 'randomMaxMinutes');
  final windowStart = _numberField(json, 'windowStartMinute');
  final windowEnd = _numberField(json, 'windowEndMinute');
  if (!fixedIntervals.contains(interval)) {
    throw BackupFormatException(BackupError.invalidData);
  }
  if (!randomMinOptions.contains(randomMin) ||
      !randomMaxOptions.contains(randomMax)) {
    throw BackupFormatException(BackupError.invalidData);
  }
  if (randomMin >= randomMax) {
    throw BackupFormatException(BackupError.invalidData);
  }
  if (windowStart < 0 ||
      windowStart > 1439 ||
      windowEnd < 0 ||
      windowEnd > 1439) {
    throw BackupFormatException(BackupError.invalidData);
  }
  return ReminderConfig(
    enabled: enabled,
    mode: mode,
    intervalMinutes: interval,
    minIntervalMinutes: randomMin,
    maxIntervalMinutes: randomMax,
    windowStartMinute: windowStart,
    windowEndMinute: windowEnd,
  );
}

ReminderMode _modeField(Map<String, dynamic> json, String key) {
  final raw = _stringField(json, key).toLowerCase();
  return ReminderMode.values.firstWhere(
    (e) => e.name == raw,
    orElse: () => throw BackupFormatException(BackupError.invalidData),
  );
}

AppThemeMode _theme(Map<String, dynamic> json) {
  final raw = _stringField(json, 'themeMode');
  return AppThemeMode.values.firstWhere(
    (e) => e.key == raw,
    orElse: () => throw BackupFormatException(BackupError.invalidData),
  );
}

AppLanguage _language(Map<String, dynamic> json) {
  final raw = _stringField(json, 'language');
  return AppLanguage.values.firstWhere(
    (e) => e.tag == raw,
    orElse: () => throw BackupFormatException(BackupError.invalidData),
  );
}

int _numberField(
  Map<String, dynamic> json,
  String key, {
  int min = -9007199254740991,
  int max = 9007199254740991,
}) {
  final value = json[key];
  if (value is! num || !value.isFinite || value != value.truncate()) {
    throw BackupFormatException(BackupError.invalidData);
  }
  final result = value.toInt();
  if (result < min || result > max) {
    throw BackupFormatException(BackupError.invalidData);
  }
  return result;
}

String _stringField(Map<String, dynamic> json, String key) {
  final value = json[key];
  if (value is! String) throw BackupFormatException(BackupError.invalidData);
  return value;
}

bool _validId(String id) => id.isNotBlank && id.length <= maxIdLength;
bool _validText(String value, int maxLength) =>
    value.isNotBlank && value.length <= maxLength;

extension _StringNotBlank on String {
  bool get isNotBlank => trim().isNotEmpty;
}
