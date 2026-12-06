import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../domain/providers/core_providers.dart';
import '../../../domain/providers/ticket_store.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class TicketWalletScreen extends ConsumerStatefulWidget {
  const TicketWalletScreen({super.key});
  @override
  ConsumerState<TicketWalletScreen> createState() => _TicketWalletScreenState();
}

class _TicketWalletScreenState extends ConsumerState<TicketWalletScreen> {
  bool _verifying = false;

  @override
  Widget build(BuildContext context) {
    final tickets = ref.watch(ticketStoreProvider).all();
    return AppScaffold(
      title: 'Ticket wallet',
      child: tickets.isEmpty
          ? const EmptyView(icon: Icons.qr_code_2,
              message: 'No downloaded tickets yet. Download one after a confirmed booking.')
          : ListView.builder(
              padding: const EdgeInsets.only(bottom: 20),
              itemCount: tickets.length,
              itemBuilder: (_, i) {
                final t = tickets[i];
                return Card(
                  child: Padding(padding: const EdgeInsets.all(16), child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Text('PNR ${t.pnr}', style: const TextStyle(
                        fontWeight: FontWeight.bold, fontSize: 17)),
                      InfoRow('Train', '${t.trainNumber} • ${t.journeyDate}'),
                      const SizedBox(height: 10),
                      Image.memory(base64Decode(t.imageBase64), width: 130, height: 130,
                        errorBuilder: (_, __, ___) => const Icon(Icons.qr_code, size: 100)),
                      const DemoBanner(text: 'Offline demonstration ticket - not valid for actual travel.'),
                      const SizedBox(height: 8),
                      Row(children: [
                        OutlinedButton.icon(
                          onPressed: _verifying ? null : () async {
                            setState(() => _verifying = true);
                            try {
                              final result = await ref.read(bookingRepositoryProvider)
                                  .verifyTicket(t.signedPayload);
                              if (mounted) {
                                showSuccess(context, result['message']?.toString() ?? 'Verified');
                              }
                            } catch (e) {
                              if (mounted) showError(context, e);
                            } finally {
                              if (mounted) setState(() => _verifying = false);
                            }
                          },
                          icon: const Icon(Icons.verified_outlined, size: 16),
                          label: const Text('Verify online')),
                      ]),
                    ])),
                );
              }),
    );
  }
}
