import 'package:flutter/material.dart';
import '../../../core/constants.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../data/models.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';
import 'my_bookings_screen.dart';

class CancellationScreen extends ConsumerStatefulWidget {
  final int bookingId;
  const CancellationScreen({super.key, required this.bookingId});
  @override
  ConsumerState<CancellationScreen> createState() => _CancellationScreenState();
}

class _CancellationScreenState extends ConsumerState<CancellationScreen> {
  late Future<Booking> _bookingFuture;
  late Future<RefundQuote> _quoteFuture;
  final _reason = TextEditingController();
  bool _busy = false;
  CancellationResult? _result;

  @override
  void initState() {
    super.initState();
    _load();
  }

  void _load() {
    final repo = ref.read(bookingRepositoryProvider);
    _bookingFuture = repo.byId(widget.bookingId);
    _quoteFuture = repo.refundQuote(widget.bookingId);
  }

  Future<void> _cancel() async {
    setState(() => _busy = true);
    try {
      final result = await ref.read(bookingRepositoryProvider).cancel(
        widget.bookingId, _reason.text.trim().isEmpty ? 'Customer request' : _reason.text.trim());
      ref.invalidate(myBookingsProvider);
      setState(() => _result = result);
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  void dispose() { _reason.dispose(); super.dispose(); }

  @override
  Widget build(BuildContext context) => AppScaffold(
    title: 'Cancel & refund',
    showBottomNav: false,
    child: _result != null
        ? ListView(padding: const EdgeInsets.all(24), children: [
            const Icon(Icons.check_circle, color: AppColors.success, size: 70),
            const SizedBox(height: 12),
            const Text('Booking cancelled', textAlign: TextAlign.center,
              style: TextStyle(fontSize: 20, fontWeight: FontWeight.bold)),
            InfoRow('PNR', _result!.pnr),
            InfoRow('Refund status', _result!.refundStatus),
            InfoRow('Estimated refund', '₹${_result!.estimatedRefund.toStringAsFixed(2)}'),
            const SizedBox(height: 20),
            PrimaryButton(label: 'Back to bookings', onPressed: () => context.go('/bookings')),
          ])
        : FutureBuilder<RefundQuote>(
            future: _quoteFuture,
            builder: (context, quote) => FutureBuilder<Booking>(
              future: _bookingFuture,
              builder: (context, booking) {
                if (quote.connectionState == ConnectionState.waiting ||
                    booking.connectionState == ConnectionState.waiting) {
                  return const LoadingView(message: 'Calculating refund...');
                }
                if (quote.hasError || booking.hasError) {
                  return ErrorView(message: (quote.error ?? booking.error).toString(),
                    onRetry: () => setState(_load));
                }
                return ListView(padding: const EdgeInsets.all(20), children: [
                  Card(child: Padding(padding: const EdgeInsets.all(18), child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Text('${booking.data!.trainNumber} • PNR ${booking.data!.pnr}',
                        style: const TextStyle(fontWeight: FontWeight.bold)),
                      InfoRow('Booked amount', '₹${quote.data!.bookingAmount.toStringAsFixed(2)}'),
                      InfoRow('Refund percent', '${quote.data!.refundPercent}%'),
                      InfoRow('Fee', '₹${quote.data!.fee.toStringAsFixed(2)}'),
                      const Divider(),
                      InfoRow('Estimated refund', '₹${quote.data!.estimatedRefund.toStringAsFixed(2)}'),
                      const SizedBox(height: 8),
                      Text(quote.data!.ruleDescription,
                        style: const TextStyle(fontSize: 12, color: AppColors.muted)),
                    ]))),
                  const DemoBanner(text: 'Refund rules are calculated by the backend and shown before cancellation.'),
                  const SizedBox(height: 12),
                  TextField(controller: _reason,
                    decoration: const InputDecoration(labelText: 'Reason (optional)')),
                  const SizedBox(height: 20),
                  PrimaryButton(label: 'Confirm cancellation', icon: Icons.cancel_outlined,
                    loading: _busy, onPressed: _cancel),
                  TextButton(onPressed: () => context.pop(), child: const Text('Keep booking')),
                ]);
              },
            ),
          ),
  );
}
