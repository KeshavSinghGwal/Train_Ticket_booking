import '../../../core/constants.dart';
import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../data/models.dart';
import '../../../domain/providers/core_providers.dart';
import '../../../domain/providers/ticket_store.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

final qrTicketProvider = FutureProvider.family<QrTicket, String>(
  (ref, pnr) => ref.read(bookingRepositoryProvider).ticket(pnr));

class QrTicketScreen extends ConsumerStatefulWidget {
  final String pnr;
  const QrTicketScreen({super.key, required this.pnr});
  @override
  ConsumerState<QrTicketScreen> createState() => _QrTicketScreenState();
}

class _QrTicketScreenState extends ConsumerState<QrTicketScreen> {
  bool _verifying = false;
  String? _verificationMessage;

  Future<void> _download(QrTicket ticket) async {
    await ref.read(ticketStoreProvider).save(ticket);
    if (mounted) showSuccess(context, 'Saved offline to Ticket Wallet');
  }

  Future<void> _verify(QrTicket ticket) async {
    setState(() => _verifying = true);
    try {
      final result = await ref.read(bookingRepositoryProvider).verifyTicket(ticket.signedPayload);
      if (mounted) setState(() {
        _verificationMessage = result['message']?.toString() ?? 'Verification complete';
      });
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _verifying = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final ticket = ref.watch(qrTicketProvider(widget.pnr));
    return AppScaffold(
      title: 'QR ticket',
      showBottomNav: false,
      child: ticket.when(
        loading: () => const LoadingView(message: 'Generating signed QR ticket...'),
        error: (e, _) => ErrorView(message: e.toString(),
          onRetry: () => ref.invalidate(qrTicketProvider)),
        data: (t) => ListView(padding: const EdgeInsets.all(20), children: [
          const DemoBanner(),
          Card(child: Padding(padding: const EdgeInsets.all(16), child: Column(children: [
            Container(
              padding: const EdgeInsets.all(10),
              decoration: BoxDecoration(color: Colors.white, border: Border.all(color: Colors.grey.shade300)),
              child: Image.memory(base64Decode(t.imageBase64), width: 230, height: 230,
                errorBuilder: (_, __, ___) => const Icon(Icons.qr_code, size: 180)),
            ),
            const SizedBox(height: 12),
            Text('PNR ${t.pnr}', style: const TextStyle(
              fontSize: 20, fontWeight: FontWeight.bold, letterSpacing: 2)),
            InfoRow('Train', t.trainNumber),
            InfoRow('Journey date', t.journeyDate),
            ...t.passengers.map((p) => InfoRow('Passenger', p)),
          ]))),
          const SizedBox(height: 12),
          const Text('Signed payload (tamper-resistant):', style: TextStyle(fontWeight: FontWeight.w600)),
          SelectableText(t.signedPayload, style: const TextStyle(fontSize: 10, color: AppColors.muted)),
          const SizedBox(height: 16),
          PrimaryButton(label: 'Save ticket offline', icon: Icons.download,
            onPressed: () => _download(t)),
          const SizedBox(height: 12),
          OutlinedButton.icon(
            onPressed: _verifying ? null : () => _verify(t),
            icon: const Icon(Icons.verified_user_outlined),
            label: const Text('Verify authenticity online')),
          if (_verificationMessage != null) ...[
            const SizedBox(height: 12),
            Text(_verificationMessage!, textAlign: TextAlign.center,
              style: const TextStyle(color: AppColors.success)),
          ],
        ]),
      ),
    );
  }
}
