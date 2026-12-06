import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/constants.dart';
import '../../../data/models.dart';
import '../../../domain/providers/booking_provider.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class SearchResultsScreen extends ConsumerWidget {
  const SearchResultsScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final state = ref.watch(searchProvider);
    return AppScaffold(
      title: '${state.from} → ${state.to}',
      actions: [IconButton(icon: const Icon(Icons.tune), tooltip: 'Sort',
        onPressed: () => context.go('/search'))],
      child: Column(children: [
        const DemoBanner(),
        if (state.loading) const Expanded(child: LoadingView(message: 'Finding trains...'))
        else if (state.error != null)
          Expanded(child: ErrorView(message: state.error!, onRetry: () => ref.read(searchProvider.notifier).search()))
        else if (state.results.isEmpty)
          const Expanded(child: EmptyView(icon: Icons.search_off,
            message: 'No direct trains found. Try the Alternative journey planner.'))
        else
          Expanded(child: ListView.builder(
            padding: const EdgeInsets.only(bottom: 16),
            itemCount: state.results.length + 1,
            itemBuilder: (_, i) {
              if (i == 0) return Padding(
                padding: const EdgeInsets.fromLTRB(20, 12, 20, 4),
                child: Row(mainAxisAlignment: MainAxisAlignment.spaceBetween, children: [
                  Text('${state.results.length} trains found',
                    style: const TextStyle(color: AppColors.muted)),
                  TextButton.icon(
                    onPressed: () => context.go('/alternatives'),
                    icon: const Icon(Icons.alt_route, size: 16), label: const Text('Alternatives')),
                ]),
              );
              return _TrainCard(train: state.results[i - 1], onTap: () {
                ref.read(bookingDraftProvider.notifier).chooseTrain(state.results[i - 1]);
                context.go('/trains/${state.results[i - 1].trainId}');
              });
            },
          )),
        if (state.results.isNotEmpty)
          SafeArea(
            child: Padding(
              padding: const EdgeInsets.fromLTRB(16, 8, 16, 12),
              child: PrimaryButton(
                label: 'No direct train? Find alternatives',
                icon: Icons.alt_route,
                onPressed: () => context.go('/alternatives'),
              ),
            ),
          ),
      ]),
    );
  }
}

class _TrainCard extends StatelessWidget {
  final TrainSearchResult train;
  final VoidCallback onTap;
  const _TrainCard({required this.train, required this.onTap});

  @override
  Widget build(BuildContext context) => Card(
    child: InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(16),
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Row(children: [
            Expanded(child: Text(train.trainName,
              style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 16))),
            StatusChip(train.scheduleStatus),
          ]),
          const SizedBox(height: 4),
          Text('${train.trainNumber}  •  ${train.distanceKm} km',
            style: const TextStyle(color: AppColors.muted, fontSize: 12)),
          const SizedBox(height: 14),
          Row(mainAxisAlignment: MainAxisAlignment.spaceBetween, children: [
            Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(train.departure.substring(0, 5), style: const TextStyle(
                fontSize: 19, fontWeight: FontWeight.bold)),
              Text(train.fromCode, style: const TextStyle(color: AppColors.muted)),
            ]),
            Column(children: [
              Text(train.durationLabel, style: const TextStyle(
                color: AppColors.muted, fontSize: 12)),
              const SizedBox(width: 90, child: Divider(height: 12)),
              const Text('direct', style: TextStyle(color: AppColors.muted, fontSize: 10)),
            ]),
            Column(crossAxisAlignment: CrossAxisAlignment.end, children: [
              Text(train.arrival.substring(0, 5), style: const TextStyle(
                fontSize: 19, fontWeight: FontWeight.bold)),
              Text(train.toCode, style: const TextStyle(color: AppColors.muted)),
            ]),
          ]),
          const SizedBox(height: 12),
          Row(children: [
            Expanded(child: Text('From ₹${train.minFare.toStringAsFixed(0)}',
              style: const TextStyle(fontWeight: FontWeight.bold, color: AppColors.primary))),
            Wrap(spacing: 6, children: train.classes.take(3).map((c) => Chip(
              label: Text('${c.classCode}: ${c.availableSeats}', style: const TextStyle(fontSize: 10)),
              visualDensity: VisualDensity.compact,
            )).toList()),
          ]),
        ]),
      ),
    ),
  );
}
