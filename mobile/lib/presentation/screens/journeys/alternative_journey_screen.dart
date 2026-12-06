import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/intl.dart';

import '../../../data/models.dart';
import '../../../domain/providers/booking_provider.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class AlternativeJourneyScreen extends ConsumerStatefulWidget {
  const AlternativeJourneyScreen({super.key});
  @override
  ConsumerState<AlternativeJourneyScreen> createState() => _AlternativeJourneyScreenState();
}

class _AlternativeJourneyScreenState extends ConsumerState<AlternativeJourneyScreen> {
  final _from = TextEditingController();
  final _to = TextEditingController();
  late DateTime _date;
  String _classCode = 'SL';
  List<AlternativeJourney> _results = [];
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    final search = ref.read(searchProvider);
    _from.text = search.from;
    _to.text = search.to;
    _date = search.date.isEmpty
        ? DateTime.now().add(const Duration(days: 1))
        : DateTime.tryParse(search.date) ?? DateTime.now().add(const Duration(days: 1));
    _classCode = search.classCode.isEmpty ? 'SL' : search.classCode;
  }

  @override
  void dispose() { _from.dispose(); _to.dispose(); super.dispose(); }

  Future<void> _search() async {
    setState(() => _busy = true);
    try {
      final results = await ref.read(trainRepositoryProvider).alternatives(
        _from.text.trim().toUpperCase(), _to.text.trim().toUpperCase(),
        DateFormat('yyyy-MM-dd').format(_date), _classCode);
      setState(() => _results = results);
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) => AppScaffold(
    title: 'Alternative journeys',
    child: ListView(padding: const EdgeInsets.all(20), children: [
      const DemoBanner(text: 'Connecting journeys respect a configurable minimum transfer buffer. Simulated data only.'),
      const SizedBox(height: 12),
      Row(children: [
        Expanded(child: TextField(controller: _from,
          decoration: const InputDecoration(labelText: 'From'))),
        const SizedBox(width: 8),
        Expanded(child: TextField(controller: _to,
          decoration: const InputDecoration(labelText: 'To'))),
      ]),
      const SizedBox(height: 12),
      Row(children: [
        Expanded(child: OutlinedButton.icon(
          onPressed: () async {
            final picked = await showDatePicker(context: context, initialDate: _date,
              firstDate: DateTime.now(), lastDate: DateTime.now().add(const Duration(days: 60)));
            if (picked != null) setState(() => _date = picked);
          },
          icon: const Icon(Icons.calendar_month_outlined, size: 16),
          label: Text(DateFormat('dd MMM').format(_date)))),
        const SizedBox(width: 8),
        Expanded(child: DropdownButtonFormField<String>(
          initialValue: _classCode,
          decoration: const InputDecoration(labelText: 'Class'),
          items: const ['SL', '3A', '2A'].map((c) => DropdownMenuItem(value: c, child: Text(c))).toList(),
          onChanged: (v) => setState(() => _classCode = v ?? 'SL'))),
      ]),
      const SizedBox(height: 18),
      PrimaryButton(label: 'Find connecting journeys', icon: Icons.alt_route,
        loading: _busy, onPressed: _search),
      const SizedBox(height: 16),
      if (_results.isEmpty)
        const EmptyView(icon: Icons.alt_route,
          message: 'No valid connections found. Adjust stations, date or class.')
      else
        ..._results.map((journey) => Card(
          child: Padding(padding: const EdgeInsets.all(16), child: Column(
            crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text('${journey.fromCode} → ${journey.toCode}',
                style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 17)),
              InfoRow('Duration', '${journey.totalDurationMinutes ~/ 60}h '
                '${journey.totalDurationMinutes % 60}m'),
              InfoRow('Transfer wait', '${journey.transferWaitMinutes} min'),
              InfoRow('Transfers', journey.transferStations.join(' → ')),
              InfoRow('Estimated fare', '₹${journey.estimatedFare.toStringAsFixed(2)}'),
              const Divider(),
              ...journey.legs.map((leg) => ListTile(
                dense: true,
                leading: const Icon(Icons.train_outlined, size: 18),
                title: Text('${leg.trainNumber} ${leg.fromCode} → ${leg.toCode}'),
                subtitle: Text('${leg.departure.substring(0, 5)} - ${leg.arrival.substring(0, 5)}'
                  ' • ₹${leg.fare.toStringAsFixed(0)}'),
              )),
              TextButton(onPressed: () {
                ref.read(bookingDraftProvider.notifier).startSearch(
                  from: journey.fromCode, to: journey.toCode,
                  date: DateFormat('yyyy-MM-dd').format(_date), clazz: _classCode);
                ref.read(searchProvider.notifier).setRoute(
                  from: journey.fromCode, to: journey.toCode,
                  date: DateFormat('yyyy-MM-dd').format(_date), classCode: _classCode);
                context.go('/results');
              }, child: const Text('Search first leg')),
            ]))),
      ),
    ]),
  );
}
