import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/constants.dart';
import '../../../data/models.dart';
import '../../../domain/providers/booking_provider.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

final trainDetailsProvider = FutureProvider.family<TrainDetails, (int, String, String, String)>((ref, args) async {
  return ref.read(trainRepositoryProvider).details(args.$1,
    date: args.$2, from: args.$3, to: args.$4);
});

class TrainDetailsScreen extends ConsumerWidget {
  final int trainId;
  const TrainDetailsScreen({super.key, required this.trainId});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final draft = ref.watch(bookingDraftProvider);
    final details = ref.watch(trainDetailsProvider((
      trainId, draft.journeyDate, draft.fromCode, draft.toCode)));
    return AppScaffold(
      title: 'Train details',
      showBottomNav: false,
      child: details.when(
        loading: () => const LoadingView(message: 'Loading train details...'),
        error: (e, _) => ErrorView(message: e.toString(), onRetry: () => ref.invalidate(trainDetailsProvider)),
        data: (train) => ListView(
          padding: const EdgeInsets.only(bottom: 90),
          children: [
            Card(child: Padding(padding: const EdgeInsets.all(18), child: Column(
              crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(train.trainName, style: Theme.of(context).textTheme.titleLarge),
                const SizedBox(height: 4),
                Text('${train.trainNumber} • ${train.trainType}',
                  style: const TextStyle(color: AppColors.muted)),
              ]))),
            const SectionTitle('Route and stops'),
            Card(child: Column(children: train.stops.map((s) => ListTile(
              dense: true,
              leading: CircleAvatar(radius: 12, backgroundColor: AppColors.primaryLight,
                child: Text('${s.stopNumber}', style: const TextStyle(fontSize: 11, color: Colors.white))),
              title: Text(s.stationName),
              subtitle: Text('${s.stationCode} • ${s.distanceKm} km'
                '${s.haltMinutes > 0 ? ' • halt ${s.haltMinutes}m' : ''}'),
              trailing: Text(s.arrival ?? s.departure, style: const TextStyle(fontWeight: FontWeight.w600)),
            )).toList())),
            const SectionTitle('Available classes'),
            ...train.classes.map((c) => Card(child: ListTile(
              title: Text('${c.classCode} - ₹${c.farePerPassenger.toStringAsFixed(0)} / passenger'),
              subtitle: Text('${c.availableSeats} seats available'
                '${c.coachPositionNote == null ? '' : '\n${c.coachPositionNote}'}'),
              trailing: ElevatedButton(
                onPressed: c.availableSeats == 0 ? null : () {
                  ref.read(bookingDraftProvider.notifier).updateClass(c.classCode);
                  context.go('/seats');
                },
                child: const Text('Select seat'),
              ),
            ))),
            const DemoBanner(),
          ],
        ),
      ),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () => context.go('/alternatives'),
        icon: const Icon(Icons.alt_route), label: const Text('Alternatives'),
      ),
    );
  }
}
