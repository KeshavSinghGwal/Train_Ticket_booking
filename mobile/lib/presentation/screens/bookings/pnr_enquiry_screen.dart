import 'package:flutter/material.dart';
import '../../../core/constants.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../data/models.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class PnrEnquiryScreen extends ConsumerStatefulWidget {
  const PnrEnquiryScreen({super.key});
  @override
  ConsumerState<PnrEnquiryScreen> createState() => _PnrEnquiryScreenState();
}

class _PnrEnquiryScreenState extends ConsumerState<PnrEnquiryScreen> {
  final _controller = TextEditingController();
  Booking? _booking;
  String? _error;
  bool _busy = false;

  @override
  void dispose() { _controller.dispose(); super.dispose(); }

  Future<void> _search() async {
    if (_controller.text.trim().length < 6) {
      setState(() => _error = 'Enter a valid PNR');
      return;
    }
    setState(() { _busy = true; _error = null; });
    try {
      final booking = await ref.read(bookingRepositoryProvider).byPnr(_controller.text.trim());
      setState(() => _booking = booking);
    } catch (e) {
      setState(() => _error = e.toString().replaceFirst('Exception: ', ''));
    } finally {
      setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) => AppScaffold(
    title: 'PNR enquiry',
    child: ListView(padding: const EdgeInsets.all(20), children: [
      TextField(controller: _controller,
        decoration: const InputDecoration(labelText: 'PNR number',
          prefixIcon: Icon(Icons.confirmation_number_outlined), hintText: 'e.g. 4VQMNZPQ65'),
        onSubmitted: (_) => _search()),
      const SizedBox(height: 16),
      PrimaryButton(label: 'Find booking', icon: Icons.search, loading: _busy, onPressed: _search),
      if (_error != null) Padding(
        padding: const EdgeInsets.only(top: 16),
        child: Text(_error!, style: const TextStyle(color: AppColors.error))),
      if (_booking != null) Card(
        margin: const EdgeInsets.only(top: 20),
        child: Padding(padding: const EdgeInsets.all(18), child: Column(
          crossAxisAlignment: CrossAxisAlignment.start, children: [
            StatusChip(_booking!.status),
            const SizedBox(height: 10),
            InfoRow('PNR', _booking!.pnr),
            InfoRow('Train', '${_booking!.trainNumber} • ${_booking!.trainName}'),
            InfoRow('Route', '${_booking!.fromCode} → ${_booking!.toCode}'),
            InfoRow('Date', _booking!.journeyDate),
            ..._booking!.passengers.map((p) => InfoRow(p.name,
              '${p.coachNumber ?? '-'}/${p.seatNumber ?? '-'} (${p.status})')),
            const SizedBox(height: 12),
            TextButton(onPressed: () => context.go('/ticket/${_booking!.pnr}'),
              child: const Text('Open QR ticket')),
          ])),
      ),
    ]),
  );
}
