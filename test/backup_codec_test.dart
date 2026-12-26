import 'dart:convert';

import 'package:clarity/backup_codec.dart';
import 'package:clarity/models.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  const sleep = Habit(
    id: 'sleep',
    name: 'Sleep control',
    question: 'Did you sleep 8 hours today?',
    createdAt: 1796000000000,
    schedule: ReminderConfig(
      enabled: true,
      mode: ReminderMode.daily,
      dailyMinute: 450,
    ),
  );
  const walk = Habit(
    id: 'walk',
    name: 'Daily walk',
    question: 'Did you walk today?',
    createdAt: 1796000100000,
    schedule: ReminderConfig(
      enabled: false,
      mode: ReminderMode.random,
      intervalMinutes: 30,
      minIntervalMinutes: 45,
      maxIntervalMinutes: 120,
      windowStartMinute: 1320,
      windowEndMinute: 360,
      dailyMinute: 540,
    ),
  );
  const sample = BackupData(
    exportedAt: 1797000000000,
    habits: [sleep, walk],
    checkIns: [
      CheckIn(
        id: 'later',
        habitId: 'sleep',
        timestamp: 1796999000000,
        yes: true,
      ),
      CheckIn(
        id: 'earlier',
        habitId: 'walk',
        timestamp: 1796000000000,
        yes: false,
      ),
    ],
    settings: AppSettings(
      themeMode: AppThemeMode.dark,
      language: AppLanguage.english,
    ),
  );

  Map<String, dynamic> encoded() =>
      jsonDecode(encodeBackup(sample)) as Map<String, dynamic>;

  Matcher throwsBackup(BackupError error) => throwsA(
    isA<BackupFormatException>().having((e) => e.error, 'error', error),
  );

  test('round trip keeps habits, schedules, check-ins and settings', () {
    final decoded = decodeBackup(encodeBackup(sample));
    expect(decoded.exportedAt, sample.exportedAt);
    expect(decoded.habits, sample.habits);
    expect(decoded.checkIns, sample.checkIns);
    expect(decoded.settings, sample.settings);
  });

  test('empty habit list round trips with default settings', () {
    const empty = BackupData(
      exportedAt: 1797000000000,
      habits: [],
      checkIns: [],
      settings: AppSettings(),
    );
    final decoded = decodeBackup(encodeBackup(empty));
    expect(decoded.habits, isEmpty);
    expect(decoded.checkIns, isEmpty);
    expect(decoded.settings, const AppSettings());
  });

  test('encoded backup uses version four and per-habit schedules', () {
    final root = encoded();
    expect(root['format'], 'clarity-backup');
    expect(root['version'], 4);
    final habit = (root['habits'] as List).first as Map<String, dynamic>;
    final schedule = habit['schedule'] as Map<String, dynamic>;
    expect(schedule['enabled'], isTrue);
    expect(schedule['mode'], 'DAILY');
    expect(schedule['dailyMinute'], 450);
    final second =
        ((root['habits'] as List)[1] as Map<String, dynamic>)['schedule']
            as Map<String, dynamic>;
    expect(second['enabled'], isFalse);
    expect(second['mode'], 'RANDOM');
    expect(second['randomMinMinutes'], 45);
    expect(second['randomMaxMinutes'], 120);
    expect(second['windowStartMinute'], 1320);
    expect(second['windowEndMinute'], 360);
    final settings = root['settings'] as Map<String, dynamic>;
    expect(settings, {'themeMode': 'dark', 'language': 'en'});
    expect(settings.containsKey('showStatusNotification'), isFalse);
    expect(root.containsKey('answers'), isFalse);
  });

  test('BOM, whitespace and unknown fields are accepted', () {
    final root = encoded();
    root['futureField'] = 'value';
    ((root['habits'] as List).first as Map<String, dynamic>)['note'] = 'extra';
    (root['settings'] as Map<String, dynamic>)['futureSetting'] = 42;
    final decoded = decodeBackup('\uFEFF  ${jsonEncode(root)}\n\t');
    expect(decoded.habits, sample.habits);
    expect(decoded.checkIns, sample.checkIns);
  });

  test('version two backup migrates global schedule to every habit', () {
    final legacy = {
      'format': 'clarity-backup',
      'version': 2,
      'exportedAt': 1797000000000,
      'habits': [
        {
          'id': 'sleep',
          'name': 'Sleep',
          'question': 'Slept well?',
          'createdAt': 1796000000000,
        },
      ],
      'checkIns': [
        {
          'id': 'c1',
          'habitId': 'sleep',
          'timestamp': 1796000100000,
          'yes': true,
        },
      ],
      'settings': {
        'remindersEnabled': true,
        'reminderMode': 'RANDOM',
        'intervalMinutes': 30,
        'randomMinMinutes': 45,
        'randomMaxMinutes': 120,
        'windowStartMinute': 480,
        'windowEndMinute': 1380,
        'themeMode': 'light',
        'language': 'ru',
        'showStatusNotification': false,
      },
    };
    final decoded = decodeBackup(jsonEncode(legacy));
    expect(
      decoded.habits.single.schedule,
      const ReminderConfig(
        enabled: true,
        mode: ReminderMode.random,
        intervalMinutes: 30,
        minIntervalMinutes: 45,
        maxIntervalMinutes: 120,
        windowStartMinute: 480,
        windowEndMinute: 1380,
        dailyMinute: 540,
      ),
    );
    expect(
      decoded.settings,
      const AppSettings(
        themeMode: AppThemeMode.light,
        language: AppLanguage.russian,
      ),
    );
    final upgraded = jsonDecode(encodeBackup(decoded)) as Map<String, dynamic>;
    expect(upgraded['version'], 4);
    expect(
      (upgraded['settings'] as Map<String, dynamic>).containsKey(
        'remindersEnabled',
      ),
      isFalse,
    );
    expect(
      (((upgraded['habits'] as List).first as Map<String, dynamic>)['schedule']
              as Map)
          .containsKey('mode'),
      isTrue,
    );
  });

  test(
    'version three backup is accepted and removed status field is ignored',
    () {
      final root = encoded()..['version'] = 3;
      (root['settings'] as Map<String, dynamic>)['showStatusNotification'] =
          'anything';
      final decoded = decodeBackup(jsonEncode(root));
      expect(decoded.habits, sample.habits);
      expect(decoded.checkIns, sample.checkIns);
    },
  );

  test('empty and malformed JSON are rejected', () {
    expect(() => decodeBackup('  \n'), throwsBackup(BackupError.empty));
    expect(
      () => decodeBackup('{not json'),
      throwsBackup(BackupError.invalidJson),
    );
    expect(
      () => decodeBackup('[1,2,3]'),
      throwsBackup(BackupError.invalidJson),
    );
    expect(() => decodeBackup('null'), throwsBackup(BackupError.invalidJson));
  });

  test('foreign files are rejected', () {
    expect(
      () => decodeBackup(jsonEncode(encoded()..['format'] = 'something')),
      throwsBackup(BackupError.notBackup),
    );
    expect(() => decodeBackup('{}'), throwsBackup(BackupError.notBackup));
  });

  test('old and unsupported versions are distinguished', () {
    expect(
      () => decodeBackup(jsonEncode(encoded()..['version'] = 1)),
      throwsBackup(BackupError.legacyVersion),
    );
    expect(
      () => decodeBackup(jsonEncode(encoded()..['version'] = 5)),
      throwsBackup(BackupError.unsupportedVersion),
    );
    expect(
      () => decodeBackup(jsonEncode(encoded()..['version'] = '4')),
      throwsBackup(BackupError.invalidData),
    );
    expect(
      () => decodeBackup(jsonEncode(encoded()..['version'] = 4.5)),
      throwsBackup(BackupError.invalidData),
    );
  });

  test('invalid export time is rejected', () {
    expect(
      () => decodeBackup(jsonEncode(encoded()..['exportedAt'] = 0)),
      throwsBackup(BackupError.invalidData),
    );
    expect(
      () => decodeBackup(jsonEncode(encoded()..remove('exportedAt'))),
      throwsBackup(BackupError.invalidData),
    );
  });

  test('habits must be valid and have unique ids and non-empty text', () {
    expect(
      () => decodeBackup(jsonEncode(encoded()..['habits'] = 'nope')),
      throwsBackup(BackupError.invalidData),
    );
    Map<String, dynamic> firstHabit(Map<String, dynamic> root) =>
        (root['habits'] as List).first as Map<String, dynamic>;
    final blankName = encoded();
    firstHabit(blankName)['name'] = '  ';
    expect(
      () => decodeBackup(jsonEncode(blankName)),
      throwsBackup(BackupError.invalidData),
    );
    final duplicate = encoded();
    ((duplicate['habits'] as List)[1] as Map<String, dynamic>)['id'] = 'sleep';
    expect(
      () => decodeBackup(jsonEncode(duplicate)),
      throwsBackup(BackupError.invalidData),
    );
    final badDate = encoded();
    firstHabit(badDate)['createdAt'] = 0;
    expect(
      () => decodeBackup(jsonEncode(badDate)),
      throwsBackup(BackupError.invalidData),
    );
  });

  test('habit schedule is required in version four', () {
    final root = encoded();
    ((root['habits'] as List).first as Map<String, dynamic>).remove('schedule');
    expect(
      () => decodeBackup(jsonEncode(root)),
      throwsBackup(BackupError.invalidData),
    );
  });

  test('invalid schedule fields are rejected', () {
    Map<String, dynamic> first(Map<String, dynamic> root) =>
        (root['habits'] as List).first as Map<String, dynamic>;
    for (final mutate in <void Function(Map<String, dynamic>)>[
      (root) => first(root)['schedule']['mode'] = 'WEEKLY',
      (root) => first(root)['schedule']['enabled'] = 'yes',
      (root) => first(root)['schedule']['dailyMinute'] = 1440,
      (root) => first(root)['schedule']['windowStartMinute'] = -1,
      (root) => first(root)['schedule']['intervalMinutes'] = 45,
      (root) => first(root)['schedule']['randomMinMinutes'] = 50,
      (root) => first(root)['schedule']['randomMaxMinutes'] = 100,
      (root) {
        first(root)['schedule']['randomMinMinutes'] = 120;
        first(root)['schedule']['randomMaxMinutes'] = 120;
      },
    ]) {
      final root = encoded();
      mutate(root);
      expect(
        () => decodeBackup(jsonEncode(root)),
        throwsBackup(BackupError.invalidData),
      );
    }
  });

  test('check-ins must reference habits and use unique boolean records', () {
    Map<String, dynamic> firstCheckIn(Map<String, dynamic> root) =>
        (root['checkIns'] as List).first as Map<String, dynamic>;
    final cases = <void Function(Map<String, dynamic>)>[
      (root) => firstCheckIn(root)['yes'] = 'true',
      (root) => firstCheckIn(root)['habitId'] = 'missing',
      (root) => firstCheckIn(root)['timestamp'] = 0,
      (root) => firstCheckIn(root)['id'] = 'earlier',
    ];
    for (final mutate in cases) {
      final root = encoded();
      mutate(root);
      expect(
        () => decodeBackup(jsonEncode(root)),
        throwsBackup(BackupError.invalidData),
      );
    }
  });

  test('settings are required and strictly validated', () {
    for (final mutate in <void Function(Map<String, dynamic>)>[
      (root) => root.remove('settings'),
      (root) =>
          (root['settings'] as Map<String, dynamic>)['themeMode'] = 'neon',
      (root) => (root['settings'] as Map<String, dynamic>)['language'] = 'de',
    ]) {
      final root = encoded();
      mutate(root);
      expect(
        () => decodeBackup(jsonEncode(root)),
        throwsBackup(BackupError.invalidData),
      );
    }
  });

  test('all modes, intervals, themes and languages decode', () {
    for (final mode in ReminderMode.values) {
      for (final interval in [15, 30, 60, 120, 180]) {
        for (final theme in AppThemeMode.values) {
          for (final language in AppLanguage.values) {
            final root = encoded();
            final habit =
                (root['habits'] as List).first as Map<String, dynamic>;
            final schedule = habit['schedule'] as Map<String, dynamic>;
            schedule['mode'] = mode.name.toUpperCase();
            schedule['intervalMinutes'] = interval;
            schedule['windowStartMinute'] = 0;
            schedule['windowEndMinute'] = 0;
            (root['settings'] as Map<String, dynamic>)['themeMode'] = theme.key;
            (root['settings'] as Map<String, dynamic>)['language'] =
                language.tag;
            final decoded = decodeBackup(jsonEncode(root));
            expect(decoded.habits.first.schedule.mode, mode);
            expect(decoded.habits.first.schedule.intervalMinutes, interval);
            expect(decoded.settings.themeMode, theme);
            expect(decoded.settings.language, language);
          }
        }
      }
    }
  });
}
