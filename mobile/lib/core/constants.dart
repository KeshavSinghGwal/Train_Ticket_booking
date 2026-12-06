import 'dart:io' show Platform;

import 'package:flutter/material.dart';

/// Override at build/run time with:
///   flutter run --dart-define=API_BASE_URL=http://192.168.1.10:8080
const String apiBaseUrl = String.fromEnvironment(
  'API_BASE_URL',
  defaultValue: 'http://10.0.2.2:8080',
);

/// Android emulator uses 10.0.2.2 to reach the host. iOS simulator and
/// desktop/web can use localhost. Adjust with --dart-define for real devices.
String resolvedBaseUrl() {
  if (apiBaseUrl != 'http://10.0.2.2:8080') return apiBaseUrl;
  try {
    if (Platform.isAndroid) return apiBaseUrl;
  } catch (_) {}
  return apiBaseUrl;
}

const String appName = 'Book By Own';
const String demoDisclaimer =
    'DEMONSTRATION ONLY - schedules, fares, PNRs and QR tickets are simulated and '
    'are not valid for actual Indian Railways / IRCTC travel.';

class AppColors {
  static const primary = Color(0xFF1B5E3A);
  static const primaryLight = Color(0xFF2E8B57);
  static const accent = Color(0xFFF2A93B);
  static const background = Color(0xFFF5F7F5);
  static const surface = Color(0xFFFFFFFF);
  static const text = Color(0xFF17211C);
  static const muted = Color(0xFF63736A);
  static const error = Color(0xFFB3261E);
  static const success = Color(0xFF1B8A5A);
}

class Endpoints {
  static const auth = '/api/auth';
  static const stations = '/api/stations';
  static const trains = '/api/trains';
  static const bookings = '/api/bookings';
  static const payments = '/api/payments';
  static const waitlist = '/api/waitlist';
  static const notifications = '/api/notifications';
  static const tickets = '/api/tickets';
  static const alternatives = '/api/alternatives';
  static const preferences = '/api/preferences';
  static const admin = '/api/admin';
  static const journeys = '/api/journeys';
  static const disruptions = '/api/disruptions';
}
