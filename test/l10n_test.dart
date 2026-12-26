import 'package:clarity/l10n.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('English and Russian dictionaries have identical non-empty keys', () {
    final en = clarityStrings['en']!;
    final ru = clarityStrings['ru']!;
    expect(en.keys.toSet(), ru.keys.toSet());
    expect(en.values.any((value) => value.trim().isEmpty), isFalse);
    expect(ru.values.any((value) => value.trim().isEmpty), isFalse);
  });

  test('both languages include the notification answer labels', () {
    expect(clarityStrings['en']!['yes'], 'Yes');
    expect(clarityStrings['en']!['no'], 'No');
    expect(clarityStrings['ru']!['yes'], 'Да');
    expect(clarityStrings['ru']!['no'], 'Нет');
  });
}
