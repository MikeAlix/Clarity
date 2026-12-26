import 'dart:math';

import 'models.dart';

const List<int> fixedIntervals = [15, 30, 60, 120, 180];
const List<int> randomMinOptions = [15, 30, 45, 60, 90, 120, 180];
const List<int> randomMaxOptions = [30, 45, 60, 90, 120, 180, 240];
const int minIntervalMinutes = 15;

bool inWindow(int minuteOfDay, int startMinute, int endMinute) {
  final minute = ((minuteOfDay % 1440) + 1440) % 1440;
  if (startMinute == endMinute) return true;
  return startMinute < endMinute
      ? minute >= startMinute && minute < endMinute
      : minute >= startMinute || minute < endMinute;
}

int _minuteOfDay(DateTime time) => time.hour * 60 + time.minute;

int nextTrigger(
  int nowMillis,
  int delayMinutes,
  int startMinute,
  int endMinute,
) {
  if (delayMinutes < 1) throw ArgumentError('delayMinutes must be positive');
  final now = DateTime.fromMillisecondsSinceEpoch(nowMillis);
  final candidate = now.add(Duration(minutes: delayMinutes));
  if (startMinute == endMinute ||
      inWindow(_minuteOfDay(candidate), startMinute, endMinute)) {
    return candidate.millisecondsSinceEpoch;
  }
  var windowStart = DateTime(
    candidate.year,
    candidate.month,
    candidate.day,
    startMinute ~/ 60,
    startMinute % 60,
  );
  if (!windowStart.isAfter(candidate)) {
    windowStart = DateTime(
      candidate.year,
      candidate.month,
      candidate.day + 1,
      startMinute ~/ 60,
      startMinute % 60,
    );
  }
  return windowStart.millisecondsSinceEpoch;
}

int nextDailyTrigger(int nowMillis, int dailyMinute) {
  final now = DateTime.fromMillisecondsSinceEpoch(nowMillis);
  final normalized = ((dailyMinute % 1440) + 1440) % 1440;
  var candidate = DateTime(
    now.year,
    now.month,
    now.day,
    normalized ~/ 60,
    normalized % 60,
  );
  if (!candidate.isAfter(now)) {
    candidate = DateTime(
      now.year,
      now.month,
      now.day + 1,
      normalized ~/ 60,
      normalized % 60,
    );
  }
  return candidate.millisecondsSinceEpoch;
}

int nextAfterFire(
  int scheduledAtMillis,
  int nowMillis,
  int nextDelayMinutes,
  int startMinute,
  int endMinute,
) {
  final candidate = nextTrigger(
    scheduledAtMillis,
    nextDelayMinutes,
    startMinute,
    endMinute,
  );
  return candidate > nowMillis
      ? candidate
      : nextTrigger(nowMillis, nextDelayMinutes, startMinute, endMinute);
}

int drawDelayMinutes(ReminderConfig config, Random random) {
  switch (config.mode) {
    case ReminderMode.daily:
      return 24 * 60;
    case ReminderMode.fixed:
      return max(config.intervalMinutes, minIntervalMinutes);
    case ReminderMode.random:
      final low = max(config.minIntervalMinutes, minIntervalMinutes);
      final high = max(config.maxIntervalMinutes, low);
      return high == low ? low : low + random.nextInt(high - low + 1);
  }
}

int nextTriggerTime(
  ReminderConfig config,
  int nowMillis, {
  int? afterFireAt,
  Random? random,
}) {
  if (config.mode == ReminderMode.daily) {
    return nextDailyTrigger(afterFireAt ?? nowMillis, config.dailyMinute);
  }
  final delay = drawDelayMinutes(config, random ?? Random());
  if (afterFireAt == null) {
    return nextTrigger(
      nowMillis,
      delay,
      config.windowStartMinute,
      config.windowEndMinute,
    );
  }
  return nextAfterFire(
    afterFireAt,
    nowMillis,
    delay,
    config.windowStartMinute,
    config.windowEndMinute,
  );
}

String clockText(int minuteOfDay) {
  final normalized = ((minuteOfDay % 1440) + 1440) % 1440;
  return '${(normalized ~/ 60).toString().padLeft(2, '0')}:${(normalized % 60).toString().padLeft(2, '0')}';
}
