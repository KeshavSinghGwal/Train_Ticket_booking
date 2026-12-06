import 'package:firebase_messaging/firebase_messaging.dart';

import '../api_exception.dart';

/// Best-effort FCM setup. Firebase is optional for local demos: if native
/// configuration is missing, the app still runs and notifications are shown
/// from the persisted backend notification list.
class FcmService {
  static Future<void> initialize() async {
    try {
      final messaging = FirebaseMessaging.instance;
      await messaging.requestPermission(alert: true, badge: true, sound: true);
      final token = await messaging.getToken();
      if (token != null) {
        // Registered with backend when the user logs in (see AuthScreen flow).
        _lastToken = token;
      }
      FirebaseMessaging.onMessage.listen((message) {
        // Foreground messages are handled by the notification screen via polling.
        // ignore: avoid_print
        print('FCM foreground: ${message.notification?.title}');
      });
    } catch (e) {
      // Firebase is optional in the educational demo environment.
      // ignore: avoid_print
      print('FCM not configured: $e');
    }
  }

  static String? _lastToken;
  static String? get token => _lastToken;

  static Future<void> registerWithBackend(
      Future<void> Function(String token) register) async {
    final token = _lastToken ?? await _safeToken();
    if (token == null) return;
    try {
      await register(token);
    } on ApiException catch (_) {
      // Device registration must never block login/booking flows.
    }
  }

  static Future<String?> _safeToken() async {
    try { return await FirebaseMessaging.instance.getToken(); } catch (_) { return null; }
  }
}
