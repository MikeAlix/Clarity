import 'dart:js_interop';

import 'package:web/web.dart' as web;

Future<bool> webNotificationsEnabled() async =>
    web.Notification.permission == 'granted';

Future<bool> requestWebNotificationsPermission() async {
  if (web.Notification.permission == 'granted') return true;
  if (web.Notification.permission == 'denied') return false;
  try {
    final result = await web.Notification.requestPermission().toDart;
    return result.toDart == 'granted';
  } catch (_) {
    return false;
  }
}

void showWebNotification(String title, String body) {
  try {
    web.Notification(title, web.NotificationOptions(body: body));
  } catch (_) {
    // The in-app prompt still works if the browser rejects a system notification.
  }
}
