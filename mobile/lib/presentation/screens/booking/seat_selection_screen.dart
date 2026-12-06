import 'package:flutter/material.dart';
import '../../../core/constants.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../data/models.dart';
import '../../../domain/providers/booking_provider.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

final seatMapProvider = FutureProvider.family<SeatMap,
    (int, String, String, String, String)>((ref, args) async {
  return ref.read(trainRepositoryProvider).seatMap(args.$1, args.$2, args.$3, args.$4, args.$5);
});

class SeatSelectionScreen extends ConsumerStatefulWidget {
  const SeatSelectionScreen({super.key});
  @override
  ConsumerState<SeatSelectionScreen> createState() => _SeatSelectionScreenState();
}

class _SeatSelectionScreenState extends ConsumerState<SeatSelectionScreen> {
  String _preference = 'NO_PREFERENCE';
  bool _adjacent = true;
  int _passengerCount = 1;
  final Set<String> _selected = {}; // coachNumber#seatNumber

  @override
  Widget build(BuildContext context) {
    final draft = ref.watch(bookingDraftProvider);
    final seatMap = ref.watch(seatMapProvider((
      draft.trainId ?? 0, draft.journeyDate, draft.fromCode, draft.toCode, draft.classCode)));
    return AppScaffold(
      title: 'Select seats',
      showBottomNav: false,
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _selected.isEmpty ? null : _continue,
        label: Text('Continue (${_selected.length}/$_passengerCount)'),
        icon: const Icon(Icons.arrow_forward),
      ),
      child: Column(children: [
        const DemoBanner(text: 'Segment-level availability: a seat can be reused on non-overlapping journey portions.'),
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 4),
          child: Column(children: [
            Row(children: [
              const Text('Passengers', style: TextStyle(fontWeight: FontWeight.w600)),
              const Spacer(),
              DropdownButton<int>(
                value: _passengerCount,
                items: List.generate(6, (i) => DropdownMenuItem(value: i + 1, child: Text('${i + 1}'))),
                onChanged: (v) => setState(() {
                  _passengerCount = v ?? 1;
                  if (_selected.length > _passengerCount) {
                    _selected.clear();
                  }
                }),
              ),
            ]),
            Wrap(spacing: 8, children: ['NO_PREFERENCE', 'WINDOW', 'AISLE'].map((p) => ChoiceChip(
              label: Text(p == 'NO_PREFERENCE' ? 'No preference' : p.toLowerCase()),
              selected: _preference == p,
              onSelected: (_) => setState(() => _preference = p),
            )).toList()),
            SwitchListTile(
              contentPadding: EdgeInsets.zero,
              title: const Text('Require adjacent seats'),
              subtitle: const Text('Group seating for all passengers'),
              value: _adjacent,
              onChanged: (v) => setState(() => _adjacent = v),
            ),
          ]),
        ),
        Expanded(child: seatMap.when(
          loading: () => const LoadingView(message: 'Loading seat map...'),
          error: (e, _) => ErrorView(message: e.toString(),
            onRetry: () => ref.invalidate(seatMapProvider)),
          data: (map) => ListView.builder(
            padding: const EdgeInsets.only(bottom: 110),
            itemCount: map.coaches.length,
            itemBuilder: (_, i) {
              final coach = map.coaches[i];
              return Card(
                child: Padding(
                  padding: const EdgeInsets.all(14),
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text('Coach ${coach.coachNumber} • ${coach.classCode}',
                      style: const TextStyle(fontWeight: FontWeight.bold)),
                    if (coach.positionNote != null)
                      Text(coach.positionNote!, style: const TextStyle(
                        fontSize: 11, color: AppColors.muted)),
                    const SizedBox(height: 10),
                    Wrap(spacing: 8, runSpacing: 8, children: coach.seats.map((seat) {
                      final key = '${coach.coachNumber}#${seat.number}';
                      final selected = _selected.contains(key);
                      return ChoiceChip(
                        label: Text(seat.number, style: const TextStyle(fontSize: 11)),
                        selected: selected,
                        disabledColor: Colors.grey.shade300,
                        onSelected: seat.occupied ? null : (_) => setState(() {
                          if (selected) {
                            _selected.remove(key);
                          } else if (_selected.length < _passengerCount) {
                            _selected.add(key);
                          } else {
                            showError(context, 'Select at most $_passengerCount seats');
                          }
                        }),
                      );
                    }).toList()),
                  ]),
                ),
              );
            },
          ),
        )),
      ]),
    );
  }

  void _continue() {
    if (_selected.length != _passengerCount) {
      showError(context, 'Select exactly $_passengerCount seat(s)');
      return;
    }
    final coach = _selected.first.split('#').first;
    final chosen = _selected.map((key) {
      final parts = key.split('#');
      return SeatInfo(number: parts[1], type: '', occupied: false);
    }).toList();
    ref.read(bookingDraftProvider.notifier).chooseSeats(
      coach, _preference, _adjacent, chosen);
    context.go('/passengers');
  }
}
