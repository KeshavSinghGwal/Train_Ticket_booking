import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/constants.dart';
import '../../../core/notifications/fcm_service.dart';
import '../../../domain/providers/auth_provider.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class ProfileScreen extends ConsumerStatefulWidget {
  const ProfileScreen({super.key});
  @override
  ConsumerState<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends ConsumerState<ProfileScreen> {
  late String _classCode;
  late String _seatPref;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    final prefs = ref.read(authProvider).profile?.preferences;
    _classCode = prefs?.preferredClass ?? 'SL';
    _seatPref = prefs?.seatPreference ?? 'NO_PREFERENCE';
    FcmService.registerWithBackend(ref.read(authRepositoryProvider).registerDevice);
  }

  Future<void> _save() async {
    setState(() => _busy = true);
    try {
      final profile = await ref.read(preferenceRepositoryProvider).savePreferences({
        'preferredClass': _classCode, 'seatPreference': _seatPref,
      });
      await ref.read(authProvider.notifier).updateProfile(profile);
      if (mounted) showSuccess(context, 'Preferences saved');
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final auth = ref.watch(authProvider);
    final profile = auth.profile;
    return AppScaffold(
      title: 'Profile',
      child: ListView(padding: const EdgeInsets.all(20), children: [
        CircleAvatar(radius: 46, backgroundColor: AppColors.primary,
          child: Text((profile?.fullName ?? 'U').substring(0, 1).toUpperCase(),
            style: const TextStyle(fontSize: 36, color: Colors.white))),
        const SizedBox(height: 12),
        Text(profile?.fullName ?? '', textAlign: TextAlign.center,
          style: Theme.of(context).textTheme.titleLarge),
        Text(profile?.email ?? profile?.mobile ?? '', textAlign: TextAlign.center,
          style: const TextStyle(color: AppColors.muted)),
        if (auth.isAdmin) const Chip(label: Text('Administrator')),
        const SizedBox(height: 20),
        const SectionTitle('Travel preferences'),
        Card(child: Padding(padding: const EdgeInsets.all(16), child: Column(children: [
          DropdownButtonFormField<String>(
            initialValue: _classCode,
            decoration: const InputDecoration(labelText: 'Preferred class'),
            items: const ['SL', '3A', '2A'].map((c) =>
              DropdownMenuItem(value: c, child: Text(c))).toList(),
            onChanged: (v) => setState(() => _classCode = v ?? 'SL')),
          const SizedBox(height: 12),
          DropdownButtonFormField<String>(
            initialValue: _seatPref,
            decoration: const InputDecoration(labelText: 'Seat preference'),
            items: const ['NO_PREFERENCE', 'WINDOW', 'AISLE'].map((p) =>
              DropdownMenuItem(value: p, child: Text(p))).toList(),
            onChanged: (v) => setState(() => _seatPref = v ?? 'NO_PREFERENCE')),
          const SizedBox(height: 16),
          PrimaryButton(label: 'Save preferences', loading: _busy, onPressed: _save),
        ]))),
        const SectionTitle('More'),
        Card(child: Column(children: [
          ListTile(leading: const Icon(Icons.route), title: const Text('Favourite routes'),
            onTap: () => context.go('/saved-routes')),
          ListTile(leading: const Icon(Icons.qr_code_2), title: const Text('Ticket wallet'),
            onTap: () => context.go('/tickets')),
          ListTile(leading: const Icon(Icons.password), title: const Text('Change password'),
            onTap: () => _changePassword(context)),
          if (auth.isAdmin)
            ListTile(leading: const Icon(Icons.admin_panel_settings),
              title: const Text('Admin dashboard'), onTap: () => context.go('/admin')),
        ])),
        const DemoBanner(),
        const SizedBox(height: 16),
        OutlinedButton.icon(
          onPressed: () async {
            await ref.read(authProvider.notifier).logout();
            if (mounted) context.go('/login');
          },
          icon: const Icon(Icons.logout), label: const Text('Log out')),
      ]),
    );
  }

  Future<void> _changePassword(BuildContext context) async {
    final current = TextEditingController();
    final next = TextEditingController();
    final result = await showDialog<bool>(
      context: context,
      builder: (_) => AlertDialog(
        title: const Text('Change password'),
        content: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(controller: current, obscureText: true,
            decoration: const InputDecoration(labelText: 'Current password')),
          TextField(controller: next, obscureText: true,
            decoration: const InputDecoration(labelText: 'New password')),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Change')),
        ],
      ),
    );
    if (result != true) return;
    try {
      await ref.read(authRepositoryProvider).changePassword(current.text, next.text);
      if (mounted) showSuccess(context, 'Password changed');
    } catch (e) {
      if (mounted) showError(context, e);
    }
  }
}
