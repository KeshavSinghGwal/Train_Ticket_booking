import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/intl.dart';

import '../../../core/constants.dart';
import '../../../domain/providers/auth_provider.dart';
import '../../../domain/providers/booking_provider.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class HomeScreen extends ConsumerStatefulWidget {
  const HomeScreen({super.key});
  @override
  ConsumerState<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends ConsumerState<HomeScreen> {
  final _from = TextEditingController(text: 'NDLS');
  final _to = TextEditingController(text: 'JP');
  DateTime _date = DateTime.now().add(const Duration(days: 1));
  String _classCode = 'SL';

  @override
  void dispose() { _from.dispose(); _to.dispose(); super.dispose(); }

  Future<void> _pickDate() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _date,
      firstDate: DateTime.now(),
      lastDate: DateTime.now().add(const Duration(days: 60)),
    );
    if (picked != null) setState(() => _date = picked);
  }

  void _search() {
    final date = DateFormat('yyyy-MM-dd').format(_date);
    ref.read(searchProvider.notifier).setRoute(
      from: _from.text.trim(), to: _to.text.trim(), date: date, classCode: _classCode);
    ref.read(bookingDraftProvider.notifier).startSearch(
      from: _from.text.trim(), to: _to.text.trim(), date: date, clazz: _classCode);
    context.go('/results');
  }

  @override
  Widget build(BuildContext context) {
    final profile = ref.watch(authProvider).profile;
    return AppScaffold(
      title: appName,
      child: ListView(
        padding: const EdgeInsets.only(bottom: 24),
        children: [
          Container(
            margin: const EdgeInsets.all(16),
            padding: const EdgeInsets.all(20),
            decoration: BoxDecoration(
              gradient: const LinearGradient(colors: [AppColors.primary, AppColors.primaryLight]),
              borderRadius: BorderRadius.circular(22),
            ),
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text('Hello, ${profile?.fullName.split(' ').first ?? 'traveller'} ☺',
                style: const TextStyle(color: Colors.white, fontSize: 20, fontWeight: FontWeight.bold)),
              const SizedBox(height: 4),
              const Text('Where would you like to go?', style: TextStyle(color: Colors.white70)),
            ]),
          ),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(18),
              child: Column(children: [
                Row(children: [
                  Expanded(child: TextField(controller: _from,
                    decoration: const InputDecoration(labelText: 'From station',
                      prefixIcon: Icon(Icons.train_outlined), hintText: 'NDLS'))),
                  IconButton(onPressed: () {
                    final a = _from.text; _from.text = _to.text; _to.text = a;
                  }, icon: const Icon(Icons.swap_horiz, color: AppColors.primary)),
                  Expanded(child: TextField(controller: _to,
                    decoration: const InputDecoration(labelText: 'To station',
                      prefixIcon: Icon(Icons.location_on_outlined), hintText: 'JP'))),
                ]),
                const SizedBox(height: 14),
                Row(children: [
                  Expanded(child: OutlinedButton.icon(
                    onPressed: _pickDate,
                    icon: const Icon(Icons.calendar_today_outlined, size: 18),
                    label: Text(DateFormat('EEE, dd MMM').format(_date)),
                  )),
                  const SizedBox(width: 12),
                  Expanded(child: DropdownButtonFormField<String>(
                    initialValue: _classCode,
                    decoration: const InputDecoration(labelText: 'Travel class'),
                    items: const ['SL', '3A', '2A'].map((c) =>
                      DropdownMenuItem(value: c, child: Text(c))).toList(),
                    onChanged: (v) => setState(() => _classCode = v ?? 'SL'),
                  )),
                ]),
                const SizedBox(height: 18),
                PrimaryButton(label: 'Search trains', icon: Icons.search, onPressed: _search),
              ]),
            ),
          ),
          const DemoBanner(),
          const SectionTitle('Popular routes'),
          SizedBox(
            height: 54,
            child: ListView(
              scrollDirection: Axis.horizontal,
              padding: const EdgeInsets.symmetric(horizontal: 16),
              children: [
                _routeChip('NDLS', 'JP'), _routeChip('NDLS', 'MUT'),
                _routeChip('NDLS', 'BCT'), _routeChip('NDLS', 'AGC'),
                _routeChip('NDLS', 'AII'),
              ],
            ),
          ),
          const SectionTitle('Quick actions'),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: GridView.count(
              shrinkWrap: true, physics: const NeverScrollableScrollPhysics(),
              crossAxisCount: 2, mainAxisSpacing: 12, crossAxisSpacing: 12,
              childAspectRatio: 2.6,
              children: [
                _action(Icons.confirmation_number_outlined, 'My bookings', '/bookings'),
                _action(Icons.qr_code_2, 'Ticket wallet', '/tickets'),
                _action(Icons.alt_route, 'Alternatives', '/alternatives'),
                _action(Icons.notifications_outlined, 'Notifications', '/notifications'),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _routeChip(String from, String to) => Padding(
    padding: const EdgeInsets.only(right: 10),
    child: ActionChip(
      avatar: const Icon(Icons.train_outlined, size: 16),
      label: Text('$from → $to'),
      onPressed: () {
        _from.text = from; _to.text = to;
        _search();
      },
    ),
  );

  Widget _action(IconData icon, String label, String route) => Card(
    margin: EdgeInsets.zero,
    child: InkWell(
      onTap: () => context.go(route),
      borderRadius: BorderRadius.circular(16),
      child: Center(child: ListTile(
        leading: Icon(icon, color: AppColors.primary), title: Text(label, style: const TextStyle(fontSize: 13)),
      )),
    ),
  );
}
