import '../../../core/constants.dart';
import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

final companionProvider = FutureProvider.family<dynamic, int>(
  (ref, id) => ref.read(bookingRepositoryProvider).companion(id));

class JourneyCompanionScreen extends ConsumerStatefulWidget {
  final int bookingId;
  const JourneyCompanionScreen({super.key, required this.bookingId});
  @override
  ConsumerState<JourneyCompanionScreen> createState() => _JourneyCompanionScreenState();
}

class _JourneyCompanionScreenState extends ConsumerState<JourneyCompanionScreen> {
  Timer? _timer;
  int _tick = 0;

  @override
  void initState() {
    super.initState();
    _timer = Timer.periodic(const Duration(minutes: 1), (_) => setState(() => _tick++));
  }

  @override
  void dispose() { _timer?.cancel(); super.dispose(); }

  @override
  Widget build(BuildContext context) {
    final companion = ref.watch(companionProvider(widget.bookingId));
    return AppScaffold(
      title: 'Journey companion',
      child: companion.when(
        loading: () => const LoadingView(message: 'Preparing your journey dashboard...'),
        error: (e, _) => ErrorView(message: e.toString()),
        data: (c) {
          final minutes = c.minutesUntilDeparture - _tick;
          return RefreshIndicator(
            onRefresh: () async => ref.invalidate(companionProvider),
            child: ListView(padding: const EdgeInsets.all(20), children: [
              Card(child: Padding(padding: const EdgeInsets.all(20), child: Column(children: [
                const Icon(Icons.schedule, size: 56, color: AppColors.primary),
                const SizedBox(height: 10),
                Text(minutes > 0 ? 'Departs in ${minutes ~/ 60}h ${minutes % 60}m'
                  : 'Journey time', style: const TextStyle(
                    fontSize: 22, fontWeight: FontWeight.bold)),
                Text(c.scheduledDeparture,
                  style: const TextStyle(color: AppColors.muted)),
              ]))),
              DemoBanner(text: c.demonstrationNote),
              const SectionTitle('Train and seat'),
              Card(child: Padding(padding: const EdgeInsets.all(16), child: Column(
                crossAxisAlignment: CrossAxisAlignment.start, children: [
                  InfoRow('Train', '${c.booking.trainNumber} • ${c.booking.trainName}'),
                  InfoRow('Route', '${c.booking.fromCode} → ${c.booking.toCode}'),
                  InfoRow('Coach', c.coachNumber ?? '-'),
                  InfoRow('Seats', c.seatNumbers ?? '-'),
                  InfoRow('PNR', c.booking.pnr),
                ]))),
              const SectionTitle('Boarding checklist'),
              Card(child: Column(children: c.boardingChecklist.map((item) => CheckboxListTile(
                dense: true, value: false,
                onChanged: (_) {},
                title: Text(item, style: const TextStyle(fontSize: 13)),
              )).toList())),
              const SizedBox(height: 16),
              if (c.ticketDownloadable)
                PrimaryButton(label: 'Open QR ticket', icon: Icons.qr_code_2,
                  onPressed: () => context.go('/ticket/${c.booking.pnr}')),
              TextButton(onPressed: () => context.go('/notifications'),
                child: const Text('View journey notifications')),
            ]),
          );
        },
      ),
    );
  }
}
