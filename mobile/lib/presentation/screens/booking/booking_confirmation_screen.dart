import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/constants.dart';
import '../../../data/models.dart';
import '../../../domain/providers/booking_provider.dart';
import '../../../domain/providers/core_providers.dart';
import '../../../domain/providers/ticket_store.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class BookingConfirmationScreen extends ConsumerStatefulWidget {
  const BookingConfirmationScreen({super.key});
  @override
  ConsumerState<BookingConfirmationScreen> createState() => _BookingConfirmationScreenState();
}

class _BookingConfirmationScreenState extends ConsumerState<BookingConfirmationScreen> {
  Future<Booking>? _future;
  bool _saving = false;

  @override
  void initState() {
    super.initState();
    final id = ref.read(bookingDraftProvider).booking?.id;
    _future = id == null ? null : ref.read(bookingRepositoryProvider).byId(id);
  }

  Future<void> _download() async {
    final pnr = ref.read(bookingDraftProvider).booking?.pnr;
    if (pnr == null) return;
    setState(() => _saving = true);
    try {
      final ticket = await ref.read(bookingRepositoryProvider).ticket(pnr);
      await ref.read(ticketStoreProvider).save(ticket);
      if (mounted) showSuccess(context, 'Ticket saved for offline viewing');
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final future = _future;
    return AppScaffold(
      title: 'Booking confirmation',
      showBottomNav: false,
      child: future == null
          ? const EmptyView(message: 'No booking to display')
          : FutureBuilder<Booking>(
              future: future,
              builder: (context, snapshot) {
                if (snapshot.connectionState == ConnectionState.waiting) {
                  return const LoadingView(message: 'Fetching booking...');
                }
                if (snapshot.hasError) return ErrorView(message: snapshot.error.toString());
                final booking = snapshot.data!;
                return ListView(padding: const EdgeInsets.all(20), children: [
                  const Icon(Icons.check_circle, color: AppColors.success, size: 76),
                  const SizedBox(height: 8),
                  const Text('Booking confirmed!', textAlign: TextAlign.center,
                    style: TextStyle(fontSize: 22, fontWeight: FontWeight.bold)),
                  const SizedBox(height: 20),
                  Card(child: Padding(padding: const EdgeInsets.all(18), child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Row(mainAxisAlignment: MainAxisAlignment.spaceBetween, children: [
                        const Text('PNR', style: TextStyle(color: AppColors.muted)),
                        SelectableText(booking.pnr, style: const TextStyle(
                          fontSize: 20, fontWeight: FontWeight.bold, letterSpacing: 2)),
                      ]),
                      const Divider(),
                      InfoRow('Train', '${booking.trainNumber} • ${booking.trainName}'),
                      InfoRow('Journey', '${booking.fromCode} → ${booking.toCode}'),
                      InfoRow('Date', booking.journeyDate),
                      InfoRow('Status', booking.status),
                      InfoRow('Amount paid', '₹${booking.fare.total.toStringAsFixed(2)}'),
                      const Divider(),
                      ...booking.passengers.map((p) => InfoRow(
                        p.name, '${p.coachNumber ?? '-'} / ${p.seatNumber ?? '-'}')),
                    ]))),
                  const DemoBanner(),
                  const SizedBox(height: 16),
                  PrimaryButton(label: 'View QR ticket', icon: Icons.qr_code_2,
                    onPressed: () => context.go('/ticket/${booking.pnr}')),
                  const SizedBox(height: 12),
                  OutlinedButton.icon(
                    onPressed: _saving ? null : _download,
                    icon: const Icon(Icons.download),
                    label: Text(_saving ? 'Saving...' : 'Download for offline use')),
                  const SizedBox(height: 12),
                  TextButton(onPressed: () => context.go('/journey/${booking.id}'),
                    child: const Text('Open Journey Companion')),
                  TextButton(onPressed: () => context.go('/bookings'),
                    child: const Text('View all bookings')),
                ]);
              }),
    );
  }
}
