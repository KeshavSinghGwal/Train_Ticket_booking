import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/constants.dart';
import '../../../domain/providers/booking_provider.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class PassengerDetailsScreen extends ConsumerStatefulWidget {
  const PassengerDetailsScreen({super.key});

  @override
  ConsumerState<PassengerDetailsScreen> createState() => _PassengerDetailsScreenState();
}

class _PassengerDetailsScreenState extends ConsumerState<PassengerDetailsScreen> {
  final _form = GlobalKey<FormState>();
  late final List<TextEditingController> _names;
  late final List<TextEditingController> _ages;
  late final List<String> _genders;
  late final List<String> _preferences;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    final draft = ref.read(bookingDraftProvider);
    final existing = draft.passengers;
    final count = draft.seats.isEmpty ? 1 : draft.seats.length;
    _names = List.generate(count, (i) => TextEditingController(
        text: i < existing.length ? existing[i].name : ''));
    _ages = List.generate(count, (i) => TextEditingController(
        text: i < existing.length ? existing[i].age.toString() : '25'));
    _genders = List.generate(count, (i) => i < existing.length ? existing[i].gender : 'MALE');
    _preferences = List.generate(count, (i) =>
        i < existing.length ? existing[i].seatPreference : draft.seatPreference);
  }

  @override
  void dispose() {
    for (final c in _names) {
      c.dispose();
    }
    for (final c in _ages) {
      c.dispose();
    }
    super.dispose();
  }

  void _syncDraft() {
    final notifier = ref.read(bookingDraftProvider.notifier);
    for (int i = 0; i < _names.length; i++) {
      notifier.setPassenger(i, PassengerDraft(
        name: _names[i].text.trim(),
        age: int.tryParse(_ages[i].text) ?? 25,
        gender: _genders[i],
        seatPreference: _preferences[i],
      ));
    }
  }

  Future<void> _submit({bool waitlist = false}) async {
    if (!_form.currentState!.validate()) return;
    _syncDraft();
    setState(() => _busy = true);
    try {
      final request = ref.read(bookingDraftProvider).toRequest();
      final repo = ref.read(bookingRepositoryProvider);
      final booking = waitlist
          ? await repo.joinWaitlist(request)
          : await repo.createBooking(request);
      ref.read(bookingDraftProvider.notifier).setBooking(booking);
      if (!mounted) return;
      if (waitlist) {
        showSuccess(context, 'Added to the waitlist');
        context.go('/waitlist/${booking.id}');
      } else {
        context.go('/payment');
      }
    } catch (e) {
      if (!mounted) return;
      showError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Widget _passengerCard(int i, BookingDraft draft) {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text('Passenger ${i + 1} • seat ${draft.seats[i].number}',
                style: const TextStyle(fontWeight: FontWeight.bold, color: AppColors.primary)),
            const SizedBox(height: 10),
            TextFormField(
              controller: _names[i],
              decoration: const InputDecoration(
                  labelText: 'Full name', prefixIcon: Icon(Icons.person_outline)),
              validator: (v) => v == null || v.trim().length < 2 ? 'Enter a valid name' : null,
            ),
            const SizedBox(height: 12),
            Row(
              children: [
                Expanded(
                  child: TextFormField(
                    controller: _ages[i],
                    keyboardType: TextInputType.number,
                    decoration: const InputDecoration(labelText: 'Age'),
                    validator: (v) {
                      final age = int.tryParse(v ?? '');
                      return age == null || age < 1 || age > 120 ? '1-120' : null;
                    },
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: DropdownButtonFormField<String>(
                    initialValue: _genders[i],
                    decoration: const InputDecoration(labelText: 'Gender'),
                    items: const ['MALE', 'FEMALE', 'OTHER']
                        .map((g) => DropdownMenuItem(value: g, child: Text(g)))
                        .toList(),
                    onChanged: (v) => setState(() => _genders[i] = v ?? 'MALE'),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 12),
            DropdownButtonFormField<String>(
              initialValue: _preferences[i],
              decoration: const InputDecoration(labelText: 'Seat preference'),
              items: const ['NO_PREFERENCE', 'WINDOW', 'AISLE']
                  .map((p) => DropdownMenuItem(value: p, child: Text(p)))
                  .toList(),
              onChanged: (v) => setState(() => _preferences[i] = v ?? 'NO_PREFERENCE'),
            ),
          ],
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final draft = ref.watch(bookingDraftProvider);
    return AppScaffold(
      title: 'Passenger details',
      showBottomNav: false,
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(20),
        child: Form(
          key: _form,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(16),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('${draft.trainNumber} • ${draft.trainName}',
                          style: const TextStyle(fontWeight: FontWeight.bold)),
                      InfoRow('Route', '${draft.fromCode} → ${draft.toCode}'),
                      InfoRow('Date', draft.journeyDate),
                      InfoRow('Class / coach', '${draft.classCode} / ${draft.coachNumber}'),
                    ],
                  ),
                ),
              ),
              const DemoBanner(),
              ...List.generate(_names.length, (i) => _passengerCard(i, draft)),
              const SizedBox(height: 20),
              PrimaryButton(
                label: 'Hold seats and continue to payment',
                icon: Icons.lock_outline,
                loading: _busy,
                onPressed: _submit,
              ),
              const SizedBox(height: 12),
              OutlinedButton.icon(
                onPressed: _busy ? null : () => _submit(waitlist: true),
                icon: const Icon(Icons.groups_outlined),
                label: const Text('Join waitlist instead'),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
