import 'package:flutter_localizations/flutter_localizations.dart'
    show GlobalWidgetsLocalizations;
import 'package:intl/date_symbol_data_local.dart';
import 'package:material_ui/material_ui.dart';

import 'app_controller.dart';
import 'models.dart';
import 'screens/root_shell.dart';
import 'theme.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await initializeDateFormatting();
  final controller = AppController();
  await controller.initialize();
  runApp(ClarityApp(controller: controller));
}

class ClarityApp extends StatelessWidget {
  const ClarityApp({super.key, required this.controller});
  final AppController controller;

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: controller,
      builder: (context, _) {
        final settings = controller.settings;
        return MaterialApp(
          title: 'Clarity',
          debugShowCheckedModeBanner: false,
          theme: clarityTheme(Brightness.light),
          darkTheme: clarityTheme(Brightness.dark),
          themeMode: switch (settings.themeMode) {
            AppThemeMode.system => ThemeMode.system,
            AppThemeMode.light => ThemeMode.light,
            AppThemeMode.dark => ThemeMode.dark,
          },
          locale: switch (settings.language) {
            AppLanguage.system => null,
            AppLanguage.russian => const Locale('ru'),
            AppLanguage.english => const Locale('en'),
          },
          supportedLocales: const [Locale('ru'), Locale('en')],
          localizationsDelegates: const [
            GlobalMaterialLocalizations.delegate,
            GlobalWidgetsLocalizations.delegate,
          ],
          home: RootShell(controller: controller),
        );
      },
    );
  }
}
