import 'package:material_ui/material_ui.dart';

import 'models.dart';
import 'reminder_math.dart';

class AppText {
  const AppText(this.lang);
  final String lang;
  bool get isRu => lang == 'ru';

  static AppText of(BuildContext context) =>
      AppText(Localizations.localeOf(context).languageCode);

  String _s(String key) => (_strings[lang] ?? _strings['en']!)[key]!;

  String fmt(String key, Map<String, Object> values) {
    var text = _s(key);
    values.forEach(
      (name, value) => text = text.replaceAll('{$name}', '$value'),
    );
    return text;
  }

  String checkInsCount(int count) => isRu
      ? '$count ${_ruPlural(count, 'отметка', 'отметки', 'отметок')}'
      : '$count ${count == 1 ? 'check-in' : 'check-ins'}';

  String habitsCount(int count) => isRu
      ? '$count ${_ruPlural(count, 'привычка', 'привычки', 'привычек')}'
      : '$count ${count == 1 ? 'habit' : 'habits'}';

  String _ruPlural(int n, String one, String few, String many) {
    final mod10 = n % 10;
    final mod100 = n % 100;
    if (mod10 == 1 && mod100 != 11) return one;
    if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return few;
    return many;
  }

  String intervalLabel(int minutes) {
    if (minutes < 60) return fmt('intervalMinutes', {'n': minutes});
    if (minutes % 60 == 0) return fmt('intervalHours', {'n': minutes ~/ 60});
    if (minutes == 90) return _s('intervalHourHalf');
    return fmt('intervalMinutes', {'n': minutes});
  }

  String scheduleSummary(ReminderConfig schedule) {
    if (!schedule.enabled) return _s('scheduleDisabledSummary');
    switch (schedule.mode) {
      case ReminderMode.daily:
        return fmt('scheduleDailySummary', {
          'time': clockText(schedule.dailyMinute),
        });
      case ReminderMode.fixed:
        return fmt('scheduleIntervalSummary', {
          'interval': intervalLabel(schedule.intervalMinutes),
          'start': clockText(schedule.windowStartMinute),
          'end': clockText(schedule.windowEndMinute),
        });
      case ReminderMode.random:
        return fmt('scheduleRandomSummary', {
          'min': intervalLabel(schedule.minIntervalMinutes),
          'max': intervalLabel(schedule.maxIntervalMinutes),
          'start': clockText(schedule.windowStartMinute),
          'end': clockText(schedule.windowEndMinute),
        });
    }
  }

  String windowDescription(int start, int end) {
    final startText = clockText(start);
    final endText = clockText(end);
    if (start == end) return _s('windowAround');
    if (start < end) {
      return fmt('windowRange', {'start': startText, 'end': endText});
    }
    return fmt('windowOvernight', {'start': startText, 'end': endText});
  }

  String backupError(BackupErrorKey error) => _s('backupError${error.name}');

  String get appName => 'Clarity';
  String get tabToday => _s('tabToday');
  String get tabHistory => _s('tabHistory');
  String get tabSettings => _s('tabSettings');
  String get addHabit => _s('addHabit');
  String get addFirstHabit => _s('addFirstHabit');
  String get add => _s('add');
  String get save => _s('save');
  String get cancel => _s('cancel');
  String get delete => _s('delete');
  String get export => _s('export');
  String get importBackup => _s('import');
  String get clear => _s('clear');
  String get allow => _s('allow');
  String get settings => _s('settings');
  String get gotIt => _s('gotIt');
  String get close => _s('close');
  String get done => _s('done');
  String get undo => _s('undo');
  String get yes => _s('yes');
  String get no => _s('no');
  String get permissionTitle => _s('permissionTitle');
  String get permissionText => _s('permissionText');
  String get greetingMorning => _s('greetingMorning');
  String get greetingDay => _s('greetingDay');
  String get greetingEvening => _s('greetingEvening');
  String get greetingNight => _s('greetingNight');
  String get myHabits => _s('myHabits');
  String get habitsEmptyTitle => _s('habitsEmptyTitle');
  String get habitsEmptyText => _s('habitsEmptyText');
  String get editHabitDesc => _s('editHabitDesc');
  String get deleteHabitDesc => _s('deleteHabitDesc');
  String get habitDialogAddTitle => _s('habitDialogAddTitle');
  String get habitDialogEditTitle => _s('habitDialogEditTitle');
  String get nameLabel => _s('nameLabel');
  String get nameHint => _s('nameHint');
  String get questionLabel => _s('questionLabel');
  String get questionHint => _s('questionHint');
  String get answerNote => _s('answerNote');
  String get nameRequired => _s('nameRequired');
  String get questionRequired => _s('questionRequired');
  String get habitSaveFailed => _s('habitSaveFailed');
  String get deleteHabitText => _s('deleteHabitText');
  String deleteHabitTitle(String name) =>
      fmt('deleteHabitTitle', {'name': name});
  String get answerRecordedYes => _s('answerRecordedYes');
  String get answerRecordedNo => _s('answerRecordedNo');
  String get habitDeleted => _s('habitDeleted');
  String get historyTitle => _s('historyTitle');
  String get historySubtitle => _s('historySubtitle');
  String get noHabitsHistoryText => _s('noHabitsHistoryText');
  String get filterAll => _s('filterAll');
  String get filterYes => _s('filterYes');
  String get filterNo => _s('filterNo');
  String get historyNoYes => _s('historyNoYes');
  String get historyNoNo => _s('historyNoNo');
  String get historyNoCheckIns => _s('historyNoCheckIns');
  String get historyNoFilterText => _s('historyNoFilterText');
  String get historyShowAll => _s('historyShowAll');
  String get chartTitle => _s('chartTitle');
  String get chartFilterYes => _s('chartFilterYes');
  String get chartFilterNo => _s('chartFilterNo');
  String get chartNoData => _s('chartNoData');
  String chartSummaryYes(int n) => fmt('chartSummaryYes', {'n': n});
  String chartSummaryNo(int n) => fmt('chartSummaryNo', {'n': n});
  String chartSummaryTotal(int n) => fmt('chartSummaryTotal', {'n': n});
  String get deleteCheckInDesc => _s('deleteCheckInDesc');
  String get checkInDeleted => _s('checkInDeleted');
  String get historyCleared => _s('historyCleared');
  String get settingsTitle => _s('settingsTitle');
  String get settingsSubtitle => _s('settingsSubtitle');
  String get timersTitle => _s('timersTitle');
  String get timersText => _s('timersText');
  String get appearanceTitle => _s('appearanceTitle');
  String get themeLabel => _s('themeLabel');
  String get themeSystem => _s('themeSystem');
  String get themeLight => _s('themeLight');
  String get themeDark => _s('themeDark');
  String get languageLabel => _s('languageLabel');
  String get languageSystem => _s('languageSystem');
  String get languageRussian => _s('languageRussian');
  String get languageEnglish => _s('languageEnglish');
  String get dataTitle => _s('dataTitle');
  String dataSummary(String count) => fmt('dataSummary', {'count': count});
  String get backupTitle => _s('backupTitle');
  String get backupText => _s('backupText');
  String get backupWarning => _s('backupWarning');
  String get clearHistory => _s('clearHistory');
  String footer(String version) => fmt('footer', {'version': version});
  String get clearHistoryDialogTitle => _s('clearHistoryDialogTitle');
  String get clearHistoryDialogText => _s('clearHistoryDialogText');
  String backupExported(String count) =>
      fmt('backupExported', {'count': count});
  String get backupExportFailed => _s('backupExportFailed');
  String get backupReadFailed => _s('backupReadFailed');
  String get backupImportTitle => _s('backupImportTitle');
  String backupImportSummary(String habits, String checkIns) =>
      fmt('backupImportSummary', {'habits': habits, 'checkIns': checkIns});
  String backupCreatedAt(String date) => fmt('backupCreatedAt', {'date': date});
  String get backupImportWarning => _s('backupImportWarning');
  String get backupImportConfirm => _s('backupImportConfirm');
  String get backupImported => _s('backupImported');
  String get backupImportFailed => _s('backupImportFailed');
  String get reliabilityTitle => _s('reliabilityTitle');
  String get reliabilityIntro => _s('reliabilityIntro');
  String get reliabilityStepsHeading => _s('reliabilityStepsHeading');
  String get reliabilitySteps => _s('reliabilitySteps');
  String get reliabilityPathsHeading => _s('reliabilityPathsHeading');
  String get reliabilityPathsNote => _s('reliabilityPathsNote');
  String get reliabilityCardIntro => _s('reliabilityCardIntro');
  String get reliabilityCardNote => _s('reliabilityCardNote');
  String get openAppSettings => _s('openAppSettings');
  String get oemXiaomi => _s('oemXiaomi');
  String get oemHuawei => _s('oemHuawei');
  String get oemSamsung => _s('oemSamsung');
  String get oemOppo => _s('oemOppo');
  String get webRemindersNote => _s('webRemindersNote');
  String get webPromptTitle => _s('webPromptTitle');
  String get dismiss => _s('dismiss');
  String get scheduleSectionTitle => _s('scheduleSectionTitle');
  String get scheduleEnabledLabel => _s('scheduleEnabledLabel');
  String get scheduleModeDaily => _s('scheduleModeDaily');
  String get modeFixed => _s('modeFixed');
  String get modeRandom => _s('modeRandom');
  String get scheduleTimeLabel => _s('scheduleTimeLabel');
  String get scheduleTimeTitle => _s('scheduleTimeTitle');
  String get scheduleWindowHint => _s('scheduleWindowHint');
  String scheduleNextText(String next) => fmt('scheduleNext', {'next': next});
  String get nextTriggerNone => _s('nextTriggerNone');
  String get nextTriggerSoon => _s('nextTriggerSoon');
  String get activeHoursTitle => _s('activeHoursTitle');
  String get activeStartTitle => _s('activeStartTitle');
  String get activeEndTitle => _s('activeEndTitle');
  String get timeFrom => _s('timeFrom');
  String get timeTo => _s('timeTo');
  String get askEvery => _s('askEvery');
  String get randomInterval => _s('randomInterval');
  String get randomFrom => _s('randomFrom');
  String get randomTo => _s('randomTo');
  String get randomHint => _s('randomHint');
  String get randomMinTitle => _s('randomMinTitle');
  String get randomMaxTitle => _s('randomMaxTitle');
  String get dayToday => _s('dayToday');
  String get dayYesterday => _s('dayYesterday');
  String dateTodayAt(String time) => fmt('dateTodayAt', {'time': time});
  String dateTomorrowAt(String time) => fmt('dateTomorrowAt', {'time': time});
  String dateRelativeToday(String time) =>
      fmt('dateRelativeToday', {'time': time});
  String dateRelativeYesterday(String time) =>
      fmt('dateRelativeYesterday', {'time': time});
  String dateOnAt(String date, String time) =>
      fmt('dateOnAt', {'date': date, 'time': time});
  String last7Yes(int n) => fmt('last7Yes', {'n': n});
  String get last7NoData => _s('last7NoData');
  String get historyBackupTabTitle => _s('historyBackupTabTitle');
  String get savedAtUnknown => _s('savedAtUnknown');
  String get defaultHabitNameHint => _s('nameHint');
  String get defaultQuestionHint => _s('questionHint');
}

enum BackupErrorKey {
  empty,
  invalidJson,
  notBackup,
  legacyVersion,
  unsupportedVersion,
  invalidData,
  tooLarge,
}

const Map<String, Map<String, String>> clarityStrings = _strings;

const Map<String, Map<String, String>> _strings = {
  'en': {
    'tabToday': 'Today',
    'tabHistory': 'History',
    'tabSettings': 'Settings',
    'addHabit': 'Add habit',
    'addFirstHabit': 'Add first habit',
    'add': 'Add',
    'save': 'Save',
    'cancel': 'Cancel',
    'delete': 'Delete',
    'export': 'Export',
    'import': 'Import',
    'clear': 'Clear',
    'allow': 'Allow',
    'settings': 'Settings',
    'gotIt': 'Got it',
    'close': 'Close',
    'done': 'Done',
    'undo': 'Undo',
    'yes': 'Yes',
    'no': 'No',
    'permissionTitle': 'Notifications are off',
    'permissionText':
        'Clarity needs notifications to ask habit questions on schedule.',
    'greetingMorning': 'Good morning',
    'greetingDay': 'Good afternoon',
    'greetingEvening': 'Good evening',
    'greetingNight': 'Good night',
    'myHabits': 'My habits',
    'habitsEmptyTitle': 'No habits yet',
    'habitsEmptyText': 'Add what you want to track. For example: “Sleep control” and the question “Did you sleep 8 hours today?”',
    'editHabitDesc': 'Edit habit',
    'deleteHabitDesc': 'Delete habit',
    'habitDialogAddTitle': 'New habit',
    'habitDialogEditTitle': 'Edit habit',
    'nameLabel': 'Name',
    'nameHint': 'For example, Sleep control',
    'questionLabel': 'Question',
    'questionHint': 'For example, Did you sleep 8 hours today?',
    'answerNote': 'You will answer this question with Yes or No.',
    'nameRequired': 'Enter a name',
    'questionRequired': 'Enter a question',
    'habitSaveFailed': 'Could not save the habit. Limit: 100 habits.',
    'deleteHabitTitle': 'Delete “{name}”?',
    'deleteHabitText':
        'The habit and all of its check-ins will be deleted permanently.',
    'answerRecordedYes': 'Recorded: Yes',
    'answerRecordedNo': 'Recorded: No',
    'habitDeleted': 'Habit deleted',
    'historyTitle': 'History',
    'historySubtitle': 'Check-ins and progress',
    'noHabitsHistoryText': 'Add a habit on the Today tab to start tracking.',
    'filterAll': 'All',
    'filterYes': 'Yes',
    'filterNo': 'No',
    'historyNoYes': 'No “Yes” check-ins',
    'historyNoNo': 'No “No” check-ins',
    'historyNoCheckIns': 'No check-ins yet',
    'historyNoFilterText':
        'Choose another filter or add a check-in on the Today tab.',
    'historyShowAll': 'Show all check-ins',
    'chartTitle': 'Last 14 days',
    'chartFilterYes': 'Showing only Yes check-ins',
    'chartFilterNo': 'Showing only No check-ins',
    'chartNoData': 'No matching check-ins in the last 14 days',
    'chartSummaryYes': 'Yes: {n}',
    'chartSummaryNo': 'No: {n}',
    'chartSummaryTotal': 'Total: {n}',
    'deleteCheckInDesc': 'Delete check-in',
    'checkInDeleted': 'Check-in deleted',
    'historyCleared': 'History cleared',
    'settingsTitle': 'Settings',
    'settingsSubtitle': 'Appearance and data',
    'timersTitle': 'Habit timers',
    'timersText': 'Each habit has its own time and frequency. Change them in the habit card on the Today tab.',
    'appearanceTitle': 'Appearance',
    'themeLabel': 'Theme',
    'themeSystem': 'System',
    'themeLight': 'Light',
    'themeDark': 'Dark',
    'languageLabel': 'Language',
    'languageSystem': 'System',
    'languageRussian': 'Русский',
    'languageEnglish': 'English',
    'dataTitle': 'Data',
    'dataSummary': '{count} · stored only on this device',
    'backupTitle': 'Backup',
    'backupText': 'Save your habits, history and settings to a JSON file or restore them from it.',
    'backupWarning': 'The file is not encrypted: keep it in a safe place. Import replaces all current data.',
    'clearHistory': 'Clear history',
    'footer':
        'Clarity · version {version}\nHabits and history stay on your device.',
    'clearHistoryDialogTitle': 'Clear history?',
    'clearHistoryDialogText':
        'All check-ins will be deleted. Your habits and settings will stay.',
    'backupExported': 'Backup saved: {count}',
    'backupExportFailed':
        'Could not save the file. Check access to the selected location.',
    'backupReadFailed': 'Could not read the selected file.',
    'backupImportTitle': 'Import backup?',
    'backupImportSummary': 'In the file: {habits}, {checkIns}.',
    'backupCreatedAt': 'Created: {date}.',
    'backupImportWarning': 'Current habits, history and settings will be replaced. This cannot be undone.',
    'backupImportConfirm': 'Import',
    'backupImported': 'Backup imported',
    'backupImportFailed': 'Could not save the imported data.',
    'backupErrorempty': 'The file is empty.',
    'backupErrorinvalidJson': 'The file is damaged: could not read JSON.',
    'backupErrornotBackup': 'This is not a Clarity backup.',
    'backupErrorlegacyVersion':
        'This backup was created by Clarity 1.x and is not supported.',
    'backupErrorunsupportedVersion': 'Backup version is not supported.',
    'backupErrorinvalidData': 'The backup contains invalid data.',
    'backupErrortooLarge':
        'The file is too large. The backup must not exceed 16 MB.',
    'reliabilityTitle': 'Keep reminders working',
    'reliabilityIntro': 'Android and manufacturer firmware may delay notifications or put the app to sleep.',
    'reliabilityStepsHeading': 'To make questions arrive on time:',
    'reliabilitySteps': '1. Allow notifications.\n2. Enable autostart for Clarity.\n3. Set battery usage to Unrestricted or Not optimized.',
    'reliabilityPathsHeading': 'Where to find it on different firmware:',
    'reliabilityPathsNote': 'Menu names vary by firmware version.',
    'reliabilityCardIntro': 'Android and firmware may delay background questions. If notifications arrive late or not at all, check:',
    'reliabilityCardNote': 'Menu names vary by firmware. Look for Battery and Autostart in app settings.',
    'openAppSettings': 'Open app settings',
    'oemXiaomi': '“Autostart” → Clarity; “Battery” → “No restrictions”',
    'oemHuawei': '“App launch” → Clarity manually; “Battery” → do not restrict',
    'oemSamsung': '“Battery” → “Background usage limits” → “Unrestricted”',
    'oemOppo': '“Autostart” and “Background activity” → allow',
    'webRemindersNote':
        'In the web version reminders work while the Clarity tab is open.',
    'webPromptTitle': 'Time for a check-in',
    'dismiss': 'Dismiss',
    'scheduleSectionTitle': 'Reminder',
    'scheduleEnabledLabel': 'Remind me on this schedule',
    'scheduleModeDaily': 'Once a day',
    'modeFixed': 'By interval',
    'modeRandom': 'Random',
    'scheduleTimeLabel': 'Time',
    'scheduleTimeTitle': 'Daily reminder time',
    'scheduleWindowHint': 'Equal start and end times mean around the clock.',
    'scheduleNext': 'Next: {next}',
    'nextTriggerNone': 'not scheduled',
    'nextTriggerSoon': 'soon',
    'activeHoursTitle': 'Active hours',
    'activeStartTitle': 'Start of active hours',
    'activeEndTitle': 'End of active hours',
    'timeFrom': 'From',
    'timeTo': 'To',
    'askEvery': 'Ask every',
    'randomInterval': 'Random interval',
    'randomFrom': 'From',
    'randomTo': 'To',
    'randomHint': 'The question arrives at a random time inside the range.',
    'randomMinTitle': 'Minimum interval',
    'randomMaxTitle': 'Maximum interval',
    'dayToday': 'Today',
    'dayYesterday': 'Yesterday',
    'dateTodayAt': 'today at {time}',
    'dateTomorrowAt': 'tomorrow at {time}',
    'dateRelativeToday': 'Today, {time}',
    'dateRelativeYesterday': 'Yesterday, {time}',
    'dateOnAt': '{date} at {time}',
    'last7Yes': 'Last 7 days: {n}% Yes',
    'last7NoData': 'No check-ins in the last 7 days',
    'intervalMinutes': '{n} min',
    'intervalHours': '{n} h',
    'intervalHourHalf': '1.5 h',
    'windowAround': 'Open 24 hours.',
    'windowRange': 'Active from {start} to {end}.',
    'windowOvernight': 'Active from {start} to {end}, overnight.',
    'scheduleDisabledSummary': 'Reminders off',
    'scheduleDailySummary': 'Daily at {time}',
    'scheduleIntervalSummary': 'Every {interval} · {start}–{end}',
    'scheduleRandomSummary': 'Random: {min}–{max} · {start}–{end}',
    'historyBackupTabTitle': 'Backup',
    'savedAtUnknown': 'Created time is unknown',
  },
  'ru': {
    'tabToday': 'Сегодня',
    'tabHistory': 'История',
    'tabSettings': 'Настройки',
    'addHabit': 'Добавить привычку',
    'addFirstHabit': 'Добавить первую привычку',
    'add': 'Добавить',
    'save': 'Сохранить',
    'cancel': 'Отмена',
    'delete': 'Удалить',
    'export': 'Экспорт',
    'import': 'Импорт',
    'clear': 'Очистить',
    'allow': 'Разрешить',
    'settings': 'Настройки',
    'gotIt': 'Понятно',
    'close': 'Закрыть',
    'done': 'Готово',
    'undo': 'Отменить',
    'yes': 'Да',
    'no': 'Нет',
    'permissionTitle': 'Уведомления выключены',
    'permissionText': 'Clarity нужно разрешение, чтобы задавать вопросы о привычках по расписанию.',
    'greetingMorning': 'Доброе утро',
    'greetingDay': 'Добрый день',
    'greetingEvening': 'Добрый вечер',
    'greetingNight': 'Доброй ночи',
    'myHabits': 'Мои привычки',
    'habitsEmptyTitle': 'Привычек пока нет',
    'habitsEmptyText': 'Добавьте то, что хотите отслеживать. Например: «Контроль сна» и вопрос «Вы спали сегодня 8 часов?»',
    'editHabitDesc': 'Изменить привычку',
    'deleteHabitDesc': 'Удалить привычку',
    'habitDialogAddTitle': 'Новая привычка',
    'habitDialogEditTitle': 'Изменить привычку',
    'nameLabel': 'Название',
    'nameHint': 'Например, Контроль сна',
    'questionLabel': 'Вопрос',
    'questionHint': 'Например, Вы спали сегодня 8 часов?',
    'answerNote': 'Отвечать на вопрос можно будет «Да» или «Нет».',
    'nameRequired': 'Введите название',
    'questionRequired': 'Введите вопрос',
    'habitSaveFailed':
        'Не удалось сохранить привычку. Максимум — 100 привычек.',
    'deleteHabitTitle': 'Удалить «{name}»?',
    'deleteHabitText':
        'Привычка и все её отметки будут удалены без возможности отмены.',
    'answerRecordedYes': 'Записано: Да',
    'answerRecordedNo': 'Записано: Нет',
    'habitDeleted': 'Привычка удалена',
    'historyTitle': 'История',
    'historySubtitle': 'Отметки и прогресс',
    'noHabitsHistoryText':
        'Добавьте привычку на вкладке «Сегодня», чтобы начать.',
    'filterAll': 'Все',
    'filterYes': 'Да',
    'filterNo': 'Нет',
    'historyNoYes': 'Нет отметок «Да»',
    'historyNoNo': 'Нет отметок «Нет»',
    'historyNoCheckIns': 'Отметок пока нет',
    'historyNoFilterText':
        'Выберите другой фильтр или добавьте отметку на вкладке «Сегодня».',
    'historyShowAll': 'Показать все отметки',
    'chartTitle': 'Последние 14 дней',
    'chartFilterYes': 'Показаны только отметки «Да»',
    'chartFilterNo': 'Показаны только отметки «Нет»',
    'chartNoData': 'За последние 14 дней подходящих отметок нет',
    'chartSummaryYes': 'Да: {n}',
    'chartSummaryNo': 'Нет: {n}',
    'chartSummaryTotal': 'Всего: {n}',
    'deleteCheckInDesc': 'Удалить отметку',
    'checkInDeleted': 'Отметка удалена',
    'historyCleared': 'История очищена',
    'settingsTitle': 'Настройки',
    'settingsSubtitle': 'Оформление и данные',
    'timersTitle': 'Таймеры привычек',
    'timersText': 'У каждой привычки своё время и периодичность. Измените их в карточке привычки на вкладке «Сегодня».',
    'appearanceTitle': 'Оформление',
    'themeLabel': 'Тема',
    'themeSystem': 'Система',
    'themeLight': 'Светлая',
    'themeDark': 'Тёмная',
    'languageLabel': 'Язык',
    'languageSystem': 'Как в системе',
    'languageRussian': 'Русский',
    'languageEnglish': 'English',
    'dataTitle': 'Данные',
    'dataSummary': '{count} · хранятся только на этом устройстве',
    'backupTitle': 'Резервная копия',
    'backupText': 'Сохраните привычки, историю и настройки в JSON-файл или восстановите их из него.',
    'backupWarning': 'Файл не зашифрован: храните его в надёжном месте. При импорте все текущие данные заменяются.',
    'clearHistory': 'Очистить историю',
    'footer': 'Clarity · версия {version}\nПривычки и история остаются на вашем устройстве.',
    'clearHistoryDialogTitle': 'Очистить историю?',
    'clearHistoryDialogText':
        'Все отметки будут удалены. Привычки и настройки сохранятся.',
    'backupExported': 'Резервная копия сохранена: {count}',
    'backupExportFailed':
        'Не удалось сохранить файл. Проверьте доступ к выбранному месту.',
    'backupReadFailed': 'Не удалось прочитать выбранный файл.',
    'backupImportTitle': 'Импортировать резервную копию?',
    'backupImportSummary': 'В файле: {habits}, {checkIns}.',
    'backupCreatedAt': 'Копия создана: {date}.',
    'backupImportWarning': 'Текущие привычки, история и настройки будут заменены. После подтверждения отменить импорт нельзя.',
    'backupImportConfirm': 'Импортировать',
    'backupImported': 'Импорт завершён',
    'backupImportFailed': 'Не удалось сохранить импортированные данные.',
    'backupErrorempty': 'Файл пустой.',
    'backupErrorinvalidJson': 'Файл повреждён: не удалось прочитать JSON.',
    'backupErrornotBackup': 'Это не резервная копия Clarity.',
    'backupErrorlegacyVersion':
        'Копия создана в Clarity 1.x и не поддерживается.',
    'backupErrorunsupportedVersion':
        'Версия резервной копии не поддерживается.',
    'backupErrorinvalidData': 'Резервная копия содержит некорректные данные.',
    'backupErrortooLarge':
        'Файл слишком большой: резервная копия не может превышать 16 МБ.',
    'reliabilityTitle': 'Чтобы напоминания не пропадали',
    'reliabilityIntro': 'Android и прошивки производителей могут задерживать уведомления или «усыплять» приложение.',
    'reliabilityStepsHeading': 'Чтобы вопросы приходили вовремя:',
    'reliabilitySteps': '1. Разрешите уведомления.\n2. Включите автозапуск для Clarity.\n3. Выберите для батареи «Без ограничений» или «Не оптимизировать».',
    'reliabilityPathsHeading': 'Где искать на разных прошивках:',
    'reliabilityPathsNote': 'Названия пунктов зависят от версии прошивки.',
    'reliabilityCardIntro': 'Android и прошивки могут задерживать фоновые вопросы. Если уведомления приходят с опозданием или не приходят, проверьте настройки:',
    'reliabilityCardNote': 'Названия пунктов зависят от версии прошивки. В настройках приложения ищите разделы «Батарея» и «Автозапуск».',
    'openAppSettings': 'Открыть настройки приложения',
    'oemXiaomi': '«Автозапуск» → Clarity; «Батарея» → «Без ограничений»',
    'oemHuawei':
        '«Запуск приложений» → Clarity вручную; «Батарея» → не ограничивать',
    'oemSamsung':
        '«Батарея» → «Ограничения фоновой работы» → «Не ограничивать»',
    'oemOppo': '«Автозапуск» и «Фоновая активность» → разрешить',
    'webRemindersNote':
        'В веб-версии напоминания работают, пока вкладка Clarity открыта.',
    'webPromptTitle': 'Пора отметить привычку',
    'dismiss': 'Закрыть',
    'scheduleSectionTitle': 'Напоминание',
    'scheduleEnabledLabel': 'Напоминать по этому расписанию',
    'scheduleModeDaily': 'Раз в день',
    'modeFixed': 'По интервалу',
    'modeRandom': 'Случайно',
    'scheduleTimeLabel': 'Время',
    'scheduleTimeTitle': 'Время ежедневного напоминания',
    'scheduleWindowHint': 'Одинаковое начало и конец — круглосуточно.',
    'scheduleNext': 'Следующее: {next}',
    'nextTriggerNone': 'пока не запланировано',
    'nextTriggerSoon': 'вот-вот',
    'activeHoursTitle': 'Активные часы',
    'activeStartTitle': 'Начало активных часов',
    'activeEndTitle': 'Конец активных часов',
    'timeFrom': 'С',
    'timeTo': 'До',
    'askEvery': 'Спрашивать каждые',
    'randomInterval': 'Случайный интервал',
    'randomFrom': 'От',
    'randomTo': 'До',
    'randomHint': 'Вопрос придёт в случайный момент внутри диапазона.',
    'randomMinTitle': 'Минимальный интервал',
    'randomMaxTitle': 'Максимальный интервал',
    'dayToday': 'Сегодня',
    'dayYesterday': 'Вчера',
    'dateTodayAt': 'сегодня в {time}',
    'dateTomorrowAt': 'завтра в {time}',
    'dateRelativeToday': 'Сегодня, {time}',
    'dateRelativeYesterday': 'Вчера, {time}',
    'dateOnAt': '{date} в {time}',
    'last7Yes': 'За 7 дней: {n}% «Да»',
    'last7NoData': 'За последние 7 дней отметок нет',
    'intervalMinutes': '{n} мин',
    'intervalHours': '{n} ч',
    'intervalHourHalf': '1,5 ч',
    'windowAround': 'Напоминания приходят круглосуточно.',
    'windowRange': 'Активно с {start} до {end}.',
    'windowOvernight':
        'Активно с {start} до {end} — окно переходит через полночь.',
    'scheduleDisabledSummary': 'Напоминания выключены',
    'scheduleDailySummary': 'Ежедневно в {time}',
    'scheduleIntervalSummary': 'Интервал: {interval} · {start}–{end}',
    'scheduleRandomSummary': 'Случайно: {min}–{max} · {start}–{end}',
    'historyBackupTabTitle': 'Резервная копия',
    'savedAtUnknown': 'Время создания неизвестно',
  },
};
