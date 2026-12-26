import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'web_notifications.dart';

const MethodChannel _channel = MethodChannel('com.claritymind.app/native');
const String _webStateKey = 'clarity_flutter_state';

bool get _useNative =>
    !kIsWeb && defaultTargetPlatform == TargetPlatform.android;

class AppStorage {
  Future<void> setMethodCallHandler(
    Future<dynamic> Function(MethodCall call)? handler,
  ) async {
    if (_useNative) _channel.setMethodCallHandler(handler);
  }

  Future<String?> loadInitialState() async {
    if (_useNative) return _channel.invokeMethod<String>('loadInitialState');
    final prefs = await SharedPreferences.getInstance();
    return prefs.getString(_webStateKey);
  }

  Future<String?> loadState() async {
    if (_useNative) return _channel.invokeMethod<String>('loadState');
    final prefs = await SharedPreferences.getInstance();
    return prefs.getString(_webStateKey);
  }

  Future<Map<String, int>> saveState(String json) async {
    if (_useNative) {
      final raw = await _channel.invokeMethod<Map<Object?, Object?>>(
        'saveState',
        json,
      );
      return _toIntMap(raw);
    }
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_webStateKey, json);
    return const {};
  }

  Future<Map<String, int>> syncReminders() async {
    if (!_useNative) return const {};
    final raw = await _channel.invokeMethod<Map<Object?, Object?>>(
      'syncReminders',
    );
    return _toIntMap(raw);
  }

  Future<bool> notificationsEnabled() async {
    if (kIsWeb) return webNotificationsEnabled();
    if (_useNative) {
      return (await _channel.invokeMethod<bool>('notificationsEnabled')) ??
          false;
    }
    return false;
  }

  Future<bool> requestNotificationPermission() async {
    if (kIsWeb) return requestWebNotificationsPermission();
    if (_useNative) {
      return (await _channel.invokeMethod<bool>(
            'requestNotificationPermission',
          )) ??
          false;
    }
    return false;
  }

  Future<void> cancelHabitNotification(String habitId) async {
    if (!_useNative) return;
    await _channel.invokeMethod<void>('cancelHabitNotification', {
      'habitId': habitId,
    });
  }

  Future<void> openAppSettings() async {
    if (!_useNative) return;
    await _channel.invokeMethod<void>('openAppSettings');
  }

  Future<void> openNotificationSettings() async {
    if (!_useNative) return;
    await _channel.invokeMethod<void>('openNotificationSettings');
  }

  Map<String, int> _toIntMap(Map<Object?, Object?>? raw) {
    if (raw == null) return const {};
    final result = <String, int>{};
    raw.forEach((key, value) {
      if (key is String && value is num) result[key] = value.toInt();
    });
    return result;
  }
}
