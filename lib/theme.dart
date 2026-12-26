import 'package:material_ui/material_ui.dart';

ThemeData clarityTheme(Brightness brightness) {
  final dark = brightness == Brightness.dark;
  final scheme =
      ColorScheme.fromSeed(
        seedColor: const Color(0xFF0F766E),
        brightness: brightness,
      ).copyWith(
        primary: dark ? const Color(0xFF5EEAD4) : const Color(0xFF0F766E),
        onPrimary: dark ? const Color(0xFF003731) : Colors.white,
        primaryContainer: dark
            ? const Color(0xFF115E59)
            : const Color(0xFFCCFBF1),
        onPrimaryContainer: dark
            ? const Color(0xFFCCFBF1)
            : const Color(0xFF0B3B37),
        secondary: dark ? const Color(0xFF2DD4BF) : const Color(0xFF0D9488),
        onSecondary: dark ? const Color(0xFF003731) : Colors.white,
        secondaryContainer: dark
            ? const Color(0xFF134E4A)
            : const Color(0xFFD5F5EF),
        onSecondaryContainer: dark
            ? const Color(0xFFCCFBF1)
            : const Color(0xFF0B3B37),
        tertiary: dark ? const Color(0xFFFBBF24) : const Color(0xFFD97706),
        onTertiary: dark ? const Color(0xFF422006) : Colors.white,
        tertiaryContainer: dark
            ? const Color(0xFF4A3308)
            : const Color(0xFFFEF3C7),
        onTertiaryContainer: dark
            ? const Color(0xFFFDE68A)
            : const Color(0xFF78350F),
        surface: dark ? const Color(0xFF101A18) : Colors.white,
        onSurface: dark ? const Color(0xFFE3EFEC) : const Color(0xFF10201D),
        onSurfaceVariant: dark
            ? const Color(0xFFA9BDB8)
            : const Color(0xFF4B615D),
        outline: dark ? const Color(0xFF5E7772) : const Color(0xFF7D938F),
        outlineVariant: dark
            ? const Color(0xFF2A3B38)
            : const Color(0xFFCFE0DC),
        error: dark ? const Color(0xFFF87171) : const Color(0xFFDC2626),
        onError: dark ? const Color(0xFF450A0A) : Colors.white,
        errorContainer: dark
            ? const Color(0xFF4C1D1D)
            : const Color(0xFFFEE2E2),
        onErrorContainer: dark
            ? const Color(0xFFFECACA)
            : const Color(0xFF7F1D1D),
        surfaceContainerLowest: dark ? const Color(0xFF060D0C) : Colors.white,
        surfaceContainerLow: dark
            ? const Color(0xFF0D1615)
            : const Color(0xFFF7FBFA),
        surfaceContainer: dark
            ? const Color(0xFF121D1B)
            : const Color(0xFFF0F6F5),
        surfaceContainerHigh: dark
            ? const Color(0xFF182523)
            : const Color(0xFFEAF2F1),
      );

  return ThemeData(
    useMaterial3: true,
    brightness: brightness,
    colorScheme: scheme,
    scaffoldBackgroundColor: dark
        ? const Color(0xFF0A1211)
        : const Color(0xFFF5F9F8),
    appBarTheme: AppBarTheme(
      backgroundColor: scheme.surface,
      foregroundColor: scheme.onSurface,
      elevation: 0,
      scrolledUnderElevation: 0,
    ),
    navigationBarTheme: NavigationBarThemeData(
      backgroundColor: scheme.surface,
      indicatorColor: scheme.primaryContainer,
      elevation: 0,
    ),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: scheme.surfaceContainer,
      border: OutlineInputBorder(
        borderRadius: BorderRadius.circular(14),
        borderSide: BorderSide(color: scheme.outlineVariant),
      ),
      enabledBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(14),
        borderSide: BorderSide(color: scheme.outlineVariant),
      ),
      focusedBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(14),
        borderSide: BorderSide(color: scheme.primary, width: 2),
      ),
    ),
  );
}
