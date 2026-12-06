import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/constants.dart';
import '../../../domain/providers/auth_provider.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/ui.dart';

class LoginScreen extends ConsumerStatefulWidget {
  const LoginScreen({super.key});
  @override
  ConsumerState<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends ConsumerState<LoginScreen> {
  final _form = GlobalKey<FormState>();
  final _identifier = TextEditingController(text: 'user@bookbyown.com');
  final _password = TextEditingController(text: 'User@1234');

  @override
  void dispose() {
    _identifier.dispose();
    _password.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!_form.currentState!.validate()) return;
    final error = await ref.read(authProvider.notifier).login(
      _identifier.text.trim(), _password.text);
    if (!mounted) return;
    if (error != null) {
      showError(context, error);
      return;
    }
    showSuccess(context, 'Welcome back!');
  }

  Future<void> _forgotPassword() async {
    final controller = TextEditingController(text: _identifier.text.trim());
    final result = await showDialog<String>(
      context: context,
      builder: (_) => AlertDialog(
        title: const Text('Reset password'),
        content: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(controller: controller, decoration: const InputDecoration(labelText: 'Email or mobile')),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(context, controller.text), child: const Text('Send OTP')),
        ],
      ),
    );
    if (result == null || result.trim().isEmpty) return;
    try {
      await ref.read(authRepositoryProvider).forgotPassword(result.trim());
      if (mounted) {
        showSuccess(context, 'Reset OTP generated. Use the OTP screen below.');
        context.go('/otp?destination=${Uri.encodeComponent(result.trim())}&purpose=RESET_PASSWORD');
      }
    } catch (e) {
      if (mounted) showError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final state = ref.watch(authProvider);
    return Scaffold(
      appBar: AppBar(title: const Text('Welcome back')),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(24),
        child: Form(
          key: _form,
          child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            const Icon(Icons.train, size: 72, color: AppColors.primary),
            const SizedBox(height: 12),
            Text('Log in to $appName', textAlign: TextAlign.center,
              style: Theme.of(context).textTheme.headlineSmall),
            const SizedBox(height: 28),
            TextFormField(
              controller: _identifier,
              decoration: const InputDecoration(labelText: 'Email or mobile number',
                prefixIcon: Icon(Icons.person_outline)),
              validator: (v) => v == null || v.trim().isEmpty ? 'Enter email or mobile' : null,
            ),
            const SizedBox(height: 16),
            TextFormField(
              controller: _password,
              obscureText: true,
              decoration: const InputDecoration(labelText: 'Password',
                prefixIcon: Icon(Icons.lock_outline)),
              validator: (v) => v == null || v.length < 8 ? 'Password must be at least 8 characters' : null,
            ),
            const SizedBox(height: 8),
            Align(alignment: Alignment.centerRight,
              child: TextButton(onPressed: _forgotPassword, child: const Text('Forgot password?'))),
            const SizedBox(height: 16),
            PrimaryButton(label: 'Log in', loading: state.loading, onPressed: _submit),
            const SizedBox(height: 16),
            Row(mainAxisAlignment: MainAxisAlignment.center, children: [
              const Text('New here? '),
              TextButton(onPressed: () => context.go('/register'), child: const Text('Create account')),
            ]),
            const DemoBanner(text: 'Demo user: user@bookbyown.com / User@1234  •  Admin: admin@bookbyown.com / Admin@123'),
          ]),
        ),
      ),
    );
  }
}
