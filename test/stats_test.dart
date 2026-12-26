import 'package:clarity/models.dart';
import 'package:clarity/stats.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  final today = DateTime(2026, 12, 20);
  int ts(DateTime date, int hour, [int minute = 0]) => DateTime(
    date.year,
    date.month,
    date.day,
    hour,
    minute,
  ).millisecondsSinceEpoch;
  CheckIn entry(
    DateTime date,
    int hour,
    bool yes, {
    int minute = 0,
    String habitId = 'sleep',
  }) => CheckIn(
    id: '$habitId-${date.toIso8601String()}-$hour-$minute-$yes',
    habitId: habitId,
    timestamp: ts(date, hour, minute),
    yes: yes,
  );
  DateTime daysAgo(int days) =>
      DateTime(today.year, today.month, today.day - days);

  test('empty history has no percentages', () {
    final stats = statsFor(const [], today);
    expect(stats.total, 0);
    expect(stats.yesPercent, isNull);
    expect(stats.last7Percent, isNull);
    expect(stats.todayYes, 0);
    expect(stats.todayNo, 0);
  });

  test('overall counts today, week and all answers', () {
    final entries = [
      entry(today, 9, true),
      entry(today, 12, false),
      entry(today, 15, true),
      entry(daysAgo(1), 20, true),
      entry(daysAgo(6), 10, true),
      entry(daysAgo(7), 10, false),
      entry(daysAgo(8), 10, true),
    ];
    final stats = statsFor(entries, today);
    expect(stats.total, 7);
    expect(stats.yes, 5);
    expect(stats.no, 2);
    expect(stats.todayYes, 2);
    expect(stats.todayNo, 1);
    expect(stats.last7Total, 5);
    expect(stats.last7Yes, 4);
    expect(stats.last7Percent, 80);
    expect(stats.yesPercent, 71);
  });

  test('answers from another habit are only counted when passed in', () {
    final sleep = [entry(today, 9, true), entry(today, 10, false)];
    final walk = [entry(today, 11, true, habitId: 'walk')];
    final sleepStats = statsFor(sleep, today);
    expect(sleepStats.total, 2);
    expect(sleepStats.yes, 1);
    expect(sleepStats.no, 1);
    final allStats = statsFor([...sleep, ...walk], today);
    expect(allStats.total, 3);
    expect(allStats.yes, 2);
    expect(allStats.no, 1);
  });

  test('daily counts cover the requested span oldest first', () {
    final entries = [
      entry(today, 9, true),
      entry(today, 10, true),
      entry(today, 11, false),
      entry(daysAgo(2), 9, false),
      entry(daysAgo(13), 9, true),
      entry(daysAgo(14), 9, true),
    ];
    final days = dailyCounts(entries, today, 14);
    expect(days.length, 14);
    expect(days.first.date, daysAgo(13));
    expect(days.last.date, today);
    expect(days.first.yes, 1);
    expect(days.first.no, 0);
    expect(days[11].yes, 0);
    expect(days[11].no, 1);
    expect(days.last.yes, 2);
    expect(days.last.no, 1);
    expect(days.last.total, 3);
    expect(days.fold<int>(0, (sum, day) => sum + day.total), 5);
  });
}
