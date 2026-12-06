import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../domain/providers/auth_provider.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class SavedRoutesScreen extends ConsumerStatefulWidget {
  const SavedRoutesScreen({super.key});
  @override
  ConsumerState<SavedRoutesScreen> createState() => _SavedRoutesScreenState();
}

class _SavedRoutesScreenState extends ConsumerState<SavedRoutesScreen> {
  bool _busy = false;

  Future<void> _add() async {
    final stations = await ref.read(trainRepositoryProvider).stations();
    for (final s in stations) { stationIdByCode[s.code] = s.id; }
    final from = TextEditingController();
    final to = TextEditingController();
    final clazz = TextEditingController(text: 'SL');
    final saved = await showDialog<bool>(
      context: context,
      builder: (_) => AlertDialog(
        title: const Text('Save favourite route'),
        content: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(controller: from, decoration: const InputDecoration(labelText: 'From station code')),
          TextField(controller: to, decoration: const InputDecoration(labelText: 'To station code')),
          TextField(controller: clazz, decoration: const InputDecoration(labelText: 'Class (SL/3A/2A)')),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Save')),
        ],
      ),
    );
    if (saved != true) return;
    setState(() => _busy = true);
    try {
      final profile = await ref.read(preferenceRepositoryProvider).saveRoute({
        'fromStationId': _stationId(from.text),
        'toStationId': _stationId(to.text),
        'classCode': clazz.text.trim().toUpperCase(),
        'seatPreference': 'NO_PREFERENCE',
      });
      await ref.read(authProvider.notifier).updateProfile(profile);
      if (mounted) showSuccess(context, 'Route saved');
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  int _stationId(String code) {
    // Station IDs are resolved by the backend using codes in the search flow;
    // for saved routes we require IDs, so look them up via the stations API.
    return stationIdByCode[code.trim().toUpperCase()] ?? 0;
  }

  final Map<String, int> stationIdByCode = {};

  @override
  void initState() {
    super.initState();
    ref.read(stationsProvider).value?.forEach((s) => stationIdByCode[s.code] = s.id);
  }

  @override
  Widget build(BuildContext context) {
    final routes = ref.watch(authProvider).profile?.savedRoutes ?? [];
    return AppScaffold(
      title: 'Saved routes',
      floatingActionButton: FloatingActionButton(
        onPressed: _busy ? null : _add, child: const Icon(Icons.add)),
      child: routes.isEmpty
          ? const EmptyView(icon: Icons.route, message: 'No saved routes yet. Tap + to add one.')
          : ListView.builder(
              itemCount: routes.length,
              itemBuilder: (_, i) {
                final r = routes[i];
                return Card(child: ListTile(
                  leading: const Icon(Icons.train_outlined),
                  title: Text('${r.fromCode} → ${r.toCode}'),
                  subtitle: Text(r.classCode ?? ''),
                  trailing: IconButton(icon: const Icon(Icons.delete_outline),
                    onPressed: () async {
                      final profile = await ref.read(preferenceRepositoryProvider).deleteRoute(r.id);
                      await ref.read(authProvider.notifier).updateProfile(profile);
                    }),
                ));
              }),
    );
  }
}
