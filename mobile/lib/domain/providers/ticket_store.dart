import 'dart:convert';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../../data/models.dart';

class TicketStore {
  static const _key = 'offline_tickets';
  final SharedPreferences _prefs;
  TicketStore(this._prefs);

  List<QrTicket> all() {
    final raw = _prefs.getStringList(_key) ?? [];
    return raw.map((s) => QrTicket.fromJson(decodeJson(s))).toList();
  }

  Future<void> save(QrTicket ticket) async {
    final tickets = all().where((t) => t.pnr != ticket.pnr).toList();
    tickets.insert(0, ticket);
    await _prefs.setStringList(
        _key, tickets.map((t) => jsonEncode({
          'pnr': t.pnr, 'signedPayload': t.signedPayload, 'imageBase64': t.imageBase64,
          'trainNumber': t.trainNumber, 'journeyDate': t.journeyDate,
          'passengers': t.passengers, 'demonstrationOnly': t.demonstrationOnly,
          'disclaimer': t.disclaimer,
        })).toList());
  }

  QrTicket? find(String pnr) {
    try { return all().firstWhere((t) => t.pnr == pnr); } catch (_) { return null; }
  }
}

final ticketStoreProvider = Provider<TicketStore>((ref) => throw UnimplementedError());
final sharedPreferencesProvider = Provider<SharedPreferences>((ref) => throw UnimplementedError());
