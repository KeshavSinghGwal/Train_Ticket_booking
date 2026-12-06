import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';

import '../../../core/constants.dart';
import '../../../data/models.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

final adminStatsProvider = FutureProvider<AdminStats>(
  (ref) => ref.read(adminRepositoryProvider).stats());
final adminBookingsProvider = FutureProvider<ApiPage<Booking>>(
  (ref) => ref.read(adminRepositoryProvider).bookings());

class AdminDashboardScreen extends ConsumerStatefulWidget {
  const AdminDashboardScreen({super.key});
  @override
  ConsumerState<AdminDashboardScreen> createState() => _AdminDashboardScreenState();
}

class _AdminDashboardScreenState extends ConsumerState<AdminDashboardScreen> {
  final _delayMinutes = TextEditingController(text: '15');
  final _reason = TextEditingController();
  late DateTime _date;
  String _type = 'DELAY';
  final _trainId = TextEditingController(text: '1');
  bool _reporting = false;

  @override
  void initState() {
    super.initState();
    _date = DateTime.now().add(const Duration(days: 1));
  }

  Future<void> _report() async {
    setState(() => _reporting = true);
    try {
      await ref.read(adminRepositoryProvider).reportDisruption({
        'trainId': int.tryParse(_trainId.text) ?? 1,
        'journeyDate': DateFormat('yyyy-MM-dd').format(_date),
        'type': _type,
        'delayMinutes': int.tryParse(_delayMinutes.text) ?? 0,
        'reason': _reason.text.trim().isEmpty ? 'Demonstration disruption' : _reason.text.trim(),
      });
      if (mounted) showSuccess(context, 'Disruption reported and customers notified');
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _reporting = false);
    }
  }

  @override
  void dispose() {
    _trainId.dispose(); _delayMinutes.dispose(); _reason.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final stats = ref.watch(adminStatsProvider);
    return DefaultTabController(
      length: 3,
      child: AppScaffold(
        title: 'Admin dashboard',
        actions: [
          Padding(padding: const EdgeInsets.only(right: 12),
            child: Center(child: Chip(label: Text('ADMIN', style: TextStyle(
              color: AppColors.primary, fontSize: 11))))),
        ],
        child: Column(children: [
          const DemoBanner(text: 'Administrative data is demonstration-only and protected by ROLE_ADMIN.'),
          const TabBar(tabs: [
            Tab(text: 'Overview', icon: Icon(Icons.dashboard_outlined, size: 18)),
            Tab(text: 'Bookings', icon: Icon(Icons.list_alt, size: 18)),
            Tab(text: 'Disruptions', icon: Icon(Icons.warning_amber_outlined, size: 18)),
          ]),
          Expanded(child: TabBarView(children: [
            stats.when(
              loading: () => const LoadingView(message: 'Loading statistics...'),
              error: (e, _) => ErrorView(message: e.toString(),
                onRetry: () => ref.invalidate(adminStatsProvider)),
              data: (s) => GridView.count(
                padding: const EdgeInsets.all(16), crossAxisCount: 2,
                mainAxisSpacing: 10, crossAxisSpacing: 10, childAspectRatio: 2.1,
                children: [
                  _stat('Users', '${s.users}', Icons.people),
                  _stat('Trains', '${s.trains}', Icons.train),
                  _stat('Stations', '${s.stations}', Icons.location_on),
                  _stat('Bookings', '${s.bookings}', Icons.confirmation_number),
                  _stat('Confirmed', '${s.confirmedBookings}', Icons.check_circle),
                  _stat('Waitlisted', '${s.waitlistedBookings}', Icons.groups),
                  _stat('Cancelled', '${s.cancelledBookings}', Icons.cancel),
                  _stat('Revenue', '₹${s.revenue.toStringAsFixed(0)}', Icons.currency_rupee),
                  _stat('Refunds', '${s.processedRefunds}', Icons.account_balance_wallet),
                  _stat('Captured', '${s.capturedPayments}', Icons.payment),
                ],
              ),
            ),
            ref.watch(adminBookingsProvider).when(
              loading: () => const LoadingView(message: 'Loading bookings...'),
              error: (e, _) => ErrorView(message: e.toString()),
              data: (page) => ListView.builder(
                itemCount: page.content.length,
                itemBuilder: (_, i) {
                  final b = page.content[i];
                  return Card(child: ListTile(
                    title: Text('${b.pnr} • ${b.trainNumber}'),
                    subtitle: Text('${b.fromCode} → ${b.toCode} • ${b.journeyDate}'),
                    trailing: StatusChip(b.status),
                  ));
                },
              ),
            ),
            ListView(padding: const EdgeInsets.all(20), children: [
              Card(child: Padding(padding: const EdgeInsets.all(16), child: Column(children: [
                TextField(controller: _trainId, keyboardType: TextInputType.number,
                  decoration: const InputDecoration(labelText: 'Train ID')),
                const SizedBox(height: 12),
                Row(children: [
                  Expanded(child: DropdownButtonFormField<String>(
                    initialValue: _type,
                    decoration: const InputDecoration(labelText: 'Type'),
                    items: const ['DELAY', 'CANCELLATION'].map((t) =>
                      DropdownMenuItem(value: t, child: Text(t))).toList(),
                    onChanged: (v) => setState(() => _type = v ?? 'DELAY'))),
                  const SizedBox(width: 10),
                  Expanded(child: TextField(controller: _delayMinutes,
                    keyboardType: TextInputType.number,
                    decoration: const InputDecoration(labelText: 'Delay (min)'))),
                ]),
                const SizedBox(height: 12),
                TextField(controller: _reason, decoration: const InputDecoration(labelText: 'Reason')),
                const SizedBox(height: 12),
                OutlinedButton.icon(
                  onPressed: () async {
                    final picked = await showDatePicker(context: context, initialDate: _date,
                      firstDate: DateTime.now(), lastDate: DateTime.now().add(const Duration(days: 45)));
                    if (picked != null) setState(() => _date = picked);
                  },
                  icon: const Icon(Icons.calendar_month_outlined, size: 16),
                  label: Text(DateFormat('yyyy-MM-dd').format(_date))),
                const SizedBox(height: 16),
                PrimaryButton(label: 'Report disruption', icon: Icons.notifications_active,
                  loading: _reporting, onPressed: _report),
              ]))),
              const Text('Reporting notifies affected users via FCM and attaches alternative journeys.',
                style: TextStyle(color: AppColors.muted, fontSize: 12)),
            ]),
          ])),
        ]),
      ),
    );
  }

  Widget _stat(String label, String value, IconData icon) => Card(
    child: Padding(padding: const EdgeInsets.all(12), child: Row(children: [
      Icon(icon, color: AppColors.primary, size: 22),
      const SizedBox(width: 10),
      Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(value, style: const TextStyle(fontSize: 17, fontWeight: FontWeight.bold)),
        Text(label, style: const TextStyle(fontSize: 11, color: AppColors.muted)),
      ])),
    ])),
  );
}
