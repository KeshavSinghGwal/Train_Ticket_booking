import 'package:flutter/material.dart';
import '../../../core/constants.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../data/models.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

final myBookingsProvider = FutureProvider<ApiPage<Booking>>(
  (ref) => ref.read(bookingRepositoryProvider).myBookings());

class MyBookingsScreen extends ConsumerWidget {
  const MyBookingsScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final bookings = ref.watch(myBookingsProvider);
    return AppScaffold(
      title: 'My bookings',
      floatingActionButton: FloatingActionButton(
        onPressed: () => context.go('/pnr'),
        child: const Icon(Icons.search)),
      child: bookings.when(
        loading: () => const LoadingView(message: 'Loading bookings...'),
        error: (e, _) => ErrorView(message: e.toString(),
          onRetry: () => ref.invalidate(myBookingsProvider)),
        data: (page) => page.content.isEmpty
            ? const EmptyView(icon: Icons.confirmation_number_outlined,
                message: 'No bookings yet. Search trains to get started.')
            : RefreshIndicator(
                onRefresh: () async => ref.invalidate(myBookingsProvider),
                child: ListView.builder(
                  padding: const EdgeInsets.only(bottom: 20),
                  itemCount: page.content.length,
                  itemBuilder: (_, i) => _BookingCard(booking: page.content[i]),
                ),
              ),
      ),
    );
  }
}

class _BookingCard extends StatelessWidget {
  final Booking booking;
  const _BookingCard({required this.booking});

  @override
  Widget build(BuildContext context) => Card(
    child: InkWell(
      onTap: () => context.go('/ticket/${booking.pnr}'),
      borderRadius: BorderRadius.circular(16),
      child: Padding(padding: const EdgeInsets.all(16), child: Column(
        crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            Expanded(child: Text('${booking.trainNumber} • ${booking.trainName}',
              style: const TextStyle(fontWeight: FontWeight.bold))),
            StatusChip(booking.status),
          ]),
          const SizedBox(height: 8),
          Text('PNR ${booking.pnr}', style: const TextStyle(
            letterSpacing: 1.5, fontWeight: FontWeight.w600)),
          const SizedBox(height: 6),
          InfoRow('Route', '${booking.fromCode} → ${booking.toCode}'),
          InfoRow('Date', booking.journeyDate),
          InfoRow('Seats', booking.passengers.map((p) => p.seatNumber ?? '-').join(', ')),
          const SizedBox(height: 10),
          Row(children: [
            TextButton(onPressed: () => context.go('/journey/${booking.id}'),
              child: const Text('Companion')),
            if (booking.status.toUpperCase() == 'CONFIRMED')
              TextButton(onPressed: () => context.go('/cancel/${booking.id}'),
                child: const Text('Cancel', style: TextStyle(color: AppColors.error))),
            if (booking.status.toUpperCase() == 'WAITLISTED')
              TextButton(onPressed: () => context.go('/waitlist/${booking.id}'),
                child: const Text('Waitlist status')),
          ]),
        ])),
    ),
  );
}
