import 'dart:math';

import 'package:clarity/models.dart';
import 'package:clarity/reminder_math.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  final day = DateTime(2026, 12, 20);
  int at(int hour, int minute, [DateTime? date]) => DateTime(
    date?.year ?? day.year,
    date?.month ?? day.month,
    date?.day ?? day.day,
    hour,
    minute,
  ).millisecondsSinceEpoch;
  const start = 8 * 60;
  const end = 23 * 60;

  test('delay inside the window is added as is', () {
    expect(nextTrigger(at(10, 0), 60, start, end), at(11, 0));
  });

  test('candidate before the window waits for opening', () {
    expect(nextTrigger(at(6, 30), 60, start, end), at(8, 0));
  });

  test('candidate after the window waits for tomorrow', () {
    final tomorrow = DateTime(day.year, day.month, day.day + 1);
    expect(nextTrigger(at(22, 30), 60, start, end), at(8, 0, tomorrow));
  });

  test('candidate exactly at closing moves to tomorrow', () {
    final tomorrow = DateTime(day.year, day.month, day.day + 1);
    expect(nextTrigger(at(22, 0), 60, start, end), at(8, 0, tomorrow));
  });

  test('candidate exactly at opening is accepted', () {
    expect(nextTrigger(at(7, 0), 60, start, end), at(8, 0));
  });

  test('wrap window accepts night hours', () {
    expect(inWindow(22 * 60, 22 * 60, 6 * 60), isTrue);
    expect(inWindow(2 * 60, 22 * 60, 6 * 60), isTrue);
    expect(inWindow(12 * 60, 22 * 60, 6 * 60), isFalse);
    expect(inWindow(6 * 60, 22 * 60, 6 * 60), isFalse);
  });

  test('equal start and end means around the clock', () {
    expect(inWindow(123, start, start), isTrue);
    expect(nextTrigger(at(2, 0), 60, 23 * 60, 23 * 60), at(3, 0));
  });

  test('rescheduling keeps the rhythm anchored to the planned time', () {
    expect(nextAfterFire(at(10, 0), at(10, 3), 60, start, end), at(11, 0));
  });

  test('a long delayed alarm counts from now', () {
    expect(nextAfterFire(at(10, 0), at(12, 30), 60, start, end), at(13, 30));
  });

  test('closing window and delayed fire moves to the next opening', () {
    final tomorrow = DateTime(day.year, day.month, day.day + 1);
    expect(
      nextAfterFire(at(22, 0), at(23, 30), 60, start, end),
      at(8, 0, tomorrow),
    );
  });

  test('fixed mode uses the configured interval', () {
    const config = ReminderConfig(
      mode: ReminderMode.fixed,
      intervalMinutes: 45,
    );
    expect(drawDelayMinutes(config, Random(1)), 45);
  });

  test('random mode stays inside the range and actually varies', () {
    const config = ReminderConfig(
      mode: ReminderMode.random,
      minIntervalMinutes: 30,
      maxIntervalMinutes: 120,
    );
    final random = Random(42);
    final draws = List.generate(500, (_) => drawDelayMinutes(config, random));
    expect(draws.every((value) => value >= 30 && value <= 120), isTrue);
    expect(draws.toSet().length, greaterThan(30));
  });

  test('daily reminder later today is scheduled for today', () {
    expect(nextDailyTrigger(at(7, 0), 9 * 60), at(9, 0));
  });

  test('daily reminder exactly now moves to tomorrow', () {
    final tomorrow = DateTime(day.year, day.month, day.day + 1);
    expect(nextDailyTrigger(at(9, 0), 9 * 60), at(9, 0, tomorrow));
  });

  test('daily reminder after its time moves to tomorrow', () {
    final tomorrow = DateTime(day.year, day.month, day.day + 1);
    expect(nextDailyTrigger(at(10, 0), 9 * 60), at(9, 0, tomorrow));
  });

  test('daily schedule ignores active window', () {
    const config = ReminderConfig(
      enabled: true,
      mode: ReminderMode.daily,
      windowStartMinute: 10 * 60,
      windowEndMinute: 12 * 60,
      dailyMinute: 9 * 60,
    );
    expect(drawDelayMinutes(config, Random(1)), 24 * 60);
    expect(
      nextTriggerTime(config, at(10, 0)),
      nextDailyTrigger(at(10, 0), 9 * 60),
    );
  });
}
