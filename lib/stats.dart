import 'models.dart';

class DayCount {
  const DayCount({required this.date, required this.yes, required this.no});
  final DateTime date;
  final int yes;
  final int no;
  int get total => yes + no;
}

class HabitStats {
  const HabitStats({
    required this.total,
    required this.yes,
    required this.no,
    required this.todayYes,
    required this.todayNo,
    required this.last7Total,
    required this.last7Yes,
  });

  final int total;
  final int yes;
  final int no;
  final int todayYes;
  final int todayNo;
  final int last7Total;
  final int last7Yes;

  int? get yesPercent => _percent(yes, total);
  int? get last7Percent => _percent(last7Yes, last7Total);
}

int? _percent(int part, int whole) =>
    whole == 0 ? null : (part * 100 / whole).round();

DateTime dateOnly(DateTime value) =>
    DateTime(value.year, value.month, value.day);

DateTime localDate(int timestamp) =>
    dateOnly(DateTime.fromMillisecondsSinceEpoch(timestamp));

bool _sameDate(DateTime a, DateTime b) =>
    a.year == b.year && a.month == b.month && a.day == b.day;

HabitStats statsFor(List<CheckIn> entries, DateTime today) {
  final weekStart = DateTime(today.year, today.month, today.day - 6);
  final week = entries.where((entry) {
    final date = localDate(entry.timestamp);
    return !date.isBefore(weekStart) && !date.isAfter(today);
  }).toList();
  return HabitStats(
    total: entries.length,
    yes: entries.where((e) => e.yes).length,
    no: entries.where((e) => !e.yes).length,
    todayYes: entries
        .where((e) => e.yes && _sameDate(localDate(e.timestamp), today))
        .length,
    todayNo: entries
        .where((e) => !e.yes && _sameDate(localDate(e.timestamp), today))
        .length,
    last7Total: week.length,
    last7Yes: week.where((e) => e.yes).length,
  );
}

List<DayCount> dailyCounts(List<CheckIn> entries, DateTime today, int days) {
  if (days < 1) throw ArgumentError('days must be positive');
  final first = DateTime(today.year, today.month, today.day - (days - 1));
  final yes = List<int>.filled(days, 0);
  final no = List<int>.filled(days, 0);
  for (final entry in entries) {
    final date = localDate(entry.timestamp);
    final index = DateTime.utc(
      date.year,
      date.month,
      date.day,
    ).difference(DateTime.utc(first.year, first.month, first.day)).inDays;
    if (index >= 0 && index < days) {
      if (entry.yes) {
        yes[index]++;
      } else {
        no[index]++;
      }
    }
  }
  return List.generate(
    days,
    (index) => DayCount(
      date: DateTime(first.year, first.month, first.day + index),
      yes: yes[index],
      no: no[index],
    ),
  );
}
