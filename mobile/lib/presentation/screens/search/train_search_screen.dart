import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/intl.dart';

import '../../../core/constants.dart';
import '../../../domain/providers/booking_provider.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class TrainSearchScreen extends ConsumerStatefulWidget {
  const TrainSearchScreen({super.key});
  @override
  ConsumerState<TrainSearchScreen> createState() => _TrainSearchScreenState();
}

class _TrainSearchScreenState extends ConsumerState<TrainSearchScreen> {
  final _form = GlobalKey<FormState>();
  final _from = TextEditingController();
  final _to = TextEditingController();
  DateTime _date = DateTime.now().add(const Duration(days: 1));
  String _classCode = '';
  String _sortBy = 'departure';
  String _sortDir = 'asc';

  @override
  void initState() {
    super.initState();
    final state = ref.read(searchProvider);
    _from.text = state.from;
    _to.text = state.to;
    if (state.date.isNotEmpty) _date = DateTime.tryParse(state.date) ?? _date;
    _classCode = state.classCode;
  }

  @override
  void dispose() { _from.dispose(); _to.dispose(); super.dispose(); }

  Future<void> _pickDate() async {
    final picked = await showDatePicker(context: context, initialDate: _date,
      firstDate: DateTime.now(), lastDate: DateTime.now().add(const Duration(days: 60)));
    if (picked != null) setState(() => _date = picked);
  }

  Future<void> _search() async {
    if (!_form.currentState!.validate()) return;
    final date = DateFormat('yyyy-MM-dd').format(_date);
    ref.read(searchProvider.notifier)
      ..setRoute(from: _from.text.trim(), to: _to.text.trim(), date: date, classCode: _classCode)
      ..setSort(_sortBy, _sortDir);
    ref.read(bookingDraftProvider.notifier).startSearch(
      from: _from.text.trim(), to: _to.text.trim(), date: date, clazz: _classCode.isEmpty ? 'SL' : _classCode);
    await ref.read(searchProvider.notifier).search();
    if (mounted) context.go('/results');
  }

  @override
  Widget build(BuildContext context) {
    final stations = ref.watch(stationsProvider);
    return AppScaffold(
      title: 'Search trains',
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(20),
        child: Form(key: _form, child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          stations.when(
            data: (list) => Row(children: [
              Expanded(child: DropdownButtonFormField<String>(
                initialValue: _from.text.isEmpty ? null : _from.text,
                decoration: const InputDecoration(labelText: 'From'),
                hint: const Text('Select station'),
                items: list.map((s) => DropdownMenuItem(value: s.code, child: Text(s.label))).toList(),
                onChanged: (v) => setState(() => _from.text = v ?? ''),
                validator: (v) => (v == null || v.isEmpty) ? 'Required' : null,
              )),
              const SizedBox(width: 10),
              IconButton(onPressed: () {
                final a = _from.text; _from.text = _to.text; _to.text = a;
              }, icon: const Icon(Icons.swap_horiz, color: AppColors.primary)),
              Expanded(child: DropdownButtonFormField<String>(
                initialValue: _to.text.isEmpty ? null : _to.text,
                decoration: const InputDecoration(labelText: 'To'),
                hint: const Text('Select station'),
                items: list.map((s) => DropdownMenuItem(value: s.code, child: Text(s.label))).toList(),
                onChanged: (v) => setState(() => _to.text = v ?? ''),
                validator: (v) => (v == null || v.isEmpty) ? 'Required' : null,
              )),
            ]),
            loading: () => const Padding(padding: EdgeInsets.all(18), child: LinearProgressIndicator()),
            error: (e, _) => Padding(padding: const EdgeInsets.all(12),
              child: Text('Stations unavailable: $e', style: const TextStyle(color: AppColors.error))),
          ),
          const SizedBox(height: 18),
          ListTile(
            contentPadding: EdgeInsets.zero,
            leading: const Icon(Icons.calendar_month, color: AppColors.primary),
            title: const Text('Journey date'),
            subtitle: Text(DateFormat('EEEE, dd MMM yyyy').format(_date)),
            trailing: TextButton(onPressed: _pickDate, child: const Text('Change')),
          ),
          const SizedBox(height: 8),
          const Text('Travel class', style: TextStyle(fontWeight: FontWeight.w600)),
          const SizedBox(height: 8),
          Wrap(spacing: 8, children: ['', 'SL', '3A', '2A'].map((c) => ChoiceChip(
            label: Text(c.isEmpty ? 'All' : c),
            selected: _classCode == c,
            onSelected: (_) => setState(() => _classCode = c),
          )).toList()),
          const SizedBox(height: 18),
          const Text('Sort by', style: TextStyle(fontWeight: FontWeight.w600)),
          const SizedBox(height: 8),
          Wrap(spacing: 8, children: [
            for (final option in ['departure', 'arrival', 'duration', 'price'])
              ChoiceChip(label: Text(option), selected: _sortBy == option,
                onSelected: (_) => setState(() => _sortBy = option)),
          ]),
          const SizedBox(height: 8),
          SegmentedButton<String>(
            segments: const [
              ButtonSegment(value: 'asc', label: Text('Ascending'), icon: Icon(Icons.arrow_upward)),
              ButtonSegment(value: 'desc', label: Text('Descending'), icon: Icon(Icons.arrow_downward)),
            ],
            selected: {_sortDir},
            onSelectionChanged: (v) => setState(() => _sortDir = v.first),
          ),
          const SizedBox(height: 24),
          primaryButton,
          const DemoBanner(),
        ])),
      ),
    );
  }

  Widget get primaryButton => Consumer(
    builder: (context, ref, _) {
      final loading = ref.watch(searchProvider).loading;
      return PrimaryButton(label: 'Find trains', icon: Icons.search,
        loading: loading, onPressed: _search);
    },
  );
}
