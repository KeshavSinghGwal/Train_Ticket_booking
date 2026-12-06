import 'package:flutter/material.dart';
import '../../../core/constants.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class WaitlistScreen extends ConsumerStatefulWidget {
  final int bookingId;
  const WaitlistScreen({super.key, required this.bookingId});
  @override
  ConsumerState<WaitlistScreen> createState() => _WaitlistScreenState();
}

class _WaitlistScreenState extends ConsumerState<WaitlistScreen> {
  late Future<dynamic> _future;

  @override
  void initState() {
    super.initState();
    _future = ref.read(bookingRepositoryProvider).waitlistStatus(widget.bookingId);
  }

  @override
  Widget build(BuildContext context) => AppScaffold(
    title: 'Waitlist status',
    showBottomNav: false,
    child: FutureBuilder<dynamic>(
      future: _future,
      builder: (context, snapshot) {
        if (snapshot.connectionState == ConnectionState.waiting) {
          return const LoadingView(message: 'Checking waitlist...');
        }
        if (snapshot.hasError) {
          return ErrorView(message: snapshot.error.toString(), onRetry: () => setState(() {
            _future = ref.read(bookingRepositoryProvider).waitlistStatus(widget.bookingId);
          }));
        }
        final status = snapshot.data!;
        return ListView(padding: const EdgeInsets.all(20), children: [
          Card(child: Padding(padding: const EdgeInsets.all(20), child: Column(children: [
            Icon(status.waitlistStatus == 'PROMOTED' ? Icons.verified
              : Icons.groups_outlined, size: 64, color: AppColors.primary),
            const SizedBox(height: 12),
            Text('PNR ${status.pnr}', style: const TextStyle(
              fontSize: 20, fontWeight: FontWeight.bold)),
            const SizedBox(height: 16),
            InfoRow('Booking status', status.bookingStatus),
            InfoRow('Waitlist status', status.waitlistStatus),
            if (status.queuePosition > 0)
              InfoRow('Queue position', '${status.queuePosition}'),
            const SizedBox(height: 10),
            Text(status.message, textAlign: TextAlign.center,
              style: const TextStyle(color: AppColors.muted, fontSize: 12)),
          ]))),
          const DemoBanner(),
          const SizedBox(height: 16),
          PrimaryButton(label: 'Refresh status', icon: Icons.refresh, onPressed: () => setState(() {
            _future = ref.read(bookingRepositoryProvider).waitlistStatus(widget.bookingId);
          })),
          TextButton(onPressed: () => context.go('/bookings'), child: const Text('My bookings')),
        ]);
      },
    ),
  );
}
