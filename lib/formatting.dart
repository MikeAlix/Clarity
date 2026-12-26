import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import 'l10n.dart';

String capitalizeFirst(String text) =>
    text.isEmpty ? text : text[0].toUpperCase() + text.substring(1);

String _lang(BuildContext context) =>
    Localizations.localeOf(context).languageCode;

String formatFullDate(BuildContext context, DateTime date) {
  final lang = _lang(context);
  final pattern = lang == 'ru' ? 'EEEE, d MMMM' : 'EEEE, MMMM d';
  return capitalizeFirst(DateFormat(pattern, lang).format(date));
}

String formatClock(DateTime date) => DateFormat('HH:mm').format(date);

String formatTime(BuildContext context, int timestamp) =>
    formatClock(DateTime.fromMillisecondsSinceEpoch(timestamp));

String dayHeaderText(BuildContext context, DateTime date, DateTime today) {
  final t = AppText.of(context);
  final todayDate = DateTime(today.year, today.month, today.day);
  final target = DateTime(date.year, date.month, date.day);
  if (target == todayDate) return t.dayToday;
  if (target == DateTime(todayDate.year, todayDate.month, todayDate.day - 1)) {
    return t.dayYesterday;
  }
  final lang = _lang(context);
  final pattern = target.year == today.year
      ? (lang == 'ru' ? 'd MMMM, EEEE' : 'EEEE, MMM d')
      : (lang == 'ru' ? 'd MMMM yyyy, EEEE' : 'EEEE, MMM d, yyyy');
  return capitalizeFirst(DateFormat(pattern, lang).format(target));
}

String relativeDateTime(BuildContext context, int timestamp, DateTime today) {
  final t = AppText.of(context);
  final moment = DateTime.fromMillisecondsSinceEpoch(timestamp);
  final date = DateTime(moment.year, moment.month, moment.day);
  final todayDate = DateTime(today.year, today.month, today.day);
  final time = formatClock(moment);
  if (date == todayDate) return t.dateRelativeToday(time);
  if (date == DateTime(todayDate.year, todayDate.month, todayDate.day - 1)) {
    return t.dateRelativeYesterday(time);
  }
  final lang = _lang(context);
  final pattern = date.year == today.year
      ? (lang == 'ru' ? 'd MMMM' : 'MMM d')
      : (lang == 'ru' ? 'd MMMM yyyy' : 'MMM d, yyyy');
  return t.dateOnAt(DateFormat(pattern, lang).format(date), time);
}

String nextTriggerText(BuildContext context, int? nextAt, DateTime today) {
  final t = AppText.of(context);
  if (nextAt == null) return t.nextTriggerNone;
  final moment = DateTime.fromMillisecondsSinceEpoch(nextAt);
  if (!moment.isAfter(DateTime.now())) return t.nextTriggerSoon;
  final date = DateTime(moment.year, moment.month, moment.day);
  final todayDate = DateTime(today.year, today.month, today.day);
  final time = formatClock(moment);
  if (date == todayDate) return t.dateTodayAt(time);
  if (date == DateTime(todayDate.year, todayDate.month, todayDate.day + 1)) {
    return t.dateTomorrowAt(time);
  }
  final lang = _lang(context);
  final pattern = date.year == today.year
      ? (lang == 'ru' ? 'd MMMM' : 'MMM d')
      : (lang == 'ru' ? 'd MMMM yyyy' : 'MMM d, yyyy');
  return t.dateOnAt(DateFormat(pattern, lang).format(date), time);
}

String backupDateText(BuildContext context, int timestamp) {
  final lang = _lang(context);
  final pattern = lang == 'ru' ? 'd MMMM yyyy, HH:mm' : 'MMM d, yyyy, HH:mm';
  return DateFormat(
    pattern,
    lang,
  ).format(DateTime.fromMillisecondsSinceEpoch(timestamp));
}
