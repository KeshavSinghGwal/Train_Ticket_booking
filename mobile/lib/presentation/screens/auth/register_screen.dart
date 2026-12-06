import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../domain/providers/auth_provider.dart';
import '../../widgets/ui.dart';

class RegisterScreen extends ConsumerStatefulWidget {
  const RegisterScreen({super.key});
  @override
  ConsumerState<RegisterScreen> createState() => _RegisterScreenState();
}

class _RegisterScreenState extends ConsumerState<RegisterScreen> {
  final _form = GlobalKey<FormState>();
  final _name = TextEditingController();
  final _email = TextEditingController();
  final _mobile = TextEditingController();
  final _password = TextEditingController();

  @override
  void dispose() {
    _name.dispose(); _email.dispose(); _mobile.dispose(); _password.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!_form.currentState!.validate()) return;
    if (_email.text.trim().isEmpty && _mobile.text.trim().isEmpty) {
      showError(context, 'Provide an email or mobile number');
      return;
    }
    final error = await ref.read(authProvider.notifier).register(
      fullName: _name.text.trim(),
      email: _email.text.trim().isEmpty ? null : _email.text.trim(),
      mobile: _mobile.text.trim().isEmpty ? null : _mobile.text.trim(),
      password: _password.text,
    );
    if (!mounted) return;
    if (error != null) { showError(context, error); return; }
    final destination = _email.text.trim().isEmpty ? _mobile.text.trim() : _email.text.trim();
    context.go('/otp?destination=${Uri.encodeComponent(destination)}&purpose=VERIFY');
  }

  @override
  Widget build(BuildContext context) {
    final loading = ref.watch(authProvider).loading;
    return Scaffold(
      appBar: AppBar(title: const Text('Create account')),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(24),
        child: Form(key: _form, child: Column(children: [
          TextFormField(controller: _name, decoration: const InputDecoration(labelText: 'Full name',
            prefixIcon: Icon(Icons.badge_outlined)),
            validator: (v) => v == null || v.trim().isEmpty ? 'Name is required' : null),
          const SizedBox(height: 14),
          TextFormField(controller: _email, keyboardType: TextInputType.emailAddress,
            decoration: const InputDecoration(labelText: 'Email (optional)', prefixIcon: Icon(Icons.email_outlined))),
          const SizedBox(height: 14),
          TextFormField(controller: _mobile, keyboardType: TextInputType.phone,
            decoration: const InputDecoration(labelText: 'Mobile (optional)', prefixIcon: Icon(Icons.phone_outlined))),
          const SizedBox(height: 14),
          TextFormField(controller: _password, obscureText: true,
            decoration: const InputDecoration(labelText: 'Password (min 8 characters)',
              prefixIcon: Icon(Icons.lock_outline)),
            validator: (v) => v == null || v.length < 8 ? 'Use at least 8 characters' : null),
          const SizedBox(height: 22),
          PrimaryButton(label: 'Register', loading: loading, onPressed: _submit),
          TextButton(onPressed: () => context.go('/login'), child: const Text('Already have an account? Log in')),
        ])),
      ),
    );
  }
}
