import 'package:flutter/material.dart';
import '../../../core/constants.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../domain/providers/auth_provider.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/ui.dart';

class OtpScreen extends ConsumerStatefulWidget {
  const OtpScreen({super.key});
  @override
  ConsumerState<OtpScreen> createState() => _OtpScreenState();
}

class _OtpScreenState extends ConsumerState<OtpScreen> {
  final _code = TextEditingController();
  late String _destination;
  late String _purpose;
  String? _devOtp;

  @override
  void initState() {
    super.initState();
    final uri = GoRouterState.of(context).uri;
    _destination = uri.queryParameters['destination'] ?? '';
    _purpose = uri.queryParameters['purpose'] ?? 'VERIFY';
    WidgetsBinding.instance.addPostFrameCallback((_) => _requestOtp());
  }

  Future<void> _requestOtp() async {
    if (_destination.isEmpty) return;
    try {
      final response = await ref.read(authRepositoryProvider).requestOtp(_destination, _purpose);
      if (mounted) setState(() => _devOtp = response['devOtp']?.toString());
    } catch (e) {
      if (mounted) showError(context, e);
    }
  }

  Future<void> _verify() async {
    if (_code.text.trim().length != 6) {
      showError(context, 'Enter the 6-digit OTP');
      return;
    }
    final error = _purpose == 'RESET_PASSWORD'
        ? await _verifyReset()
        : await ref.read(authProvider.notifier).verifyOtp(_destination, _code.text.trim());
    if (!mounted) return;
    if (error != null) { showError(context, error); return; }
    showSuccess(context, 'OTP verified');
    context.go('/login');
  }

  Future<String?> _verifyReset() async {
    try {
      await ref.read(authRepositoryProvider).resetPassword(
        _destination, _code.text.trim(), 'NewPassword@123');
      return null;
    } catch (e) {
      return e.toString().replaceFirst('Exception: ', '');
    }
  }

  @override
  void dispose() { _code.dispose(); super.dispose(); }

  @override
  Widget build(BuildContext context) {
    final loading = ref.watch(authProvider).loading;
    return Scaffold(
      appBar: AppBar(title: const Text('Verify OTP')),
      body: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          const Icon(Icons.sms_outlined, size: 64, color: AppColors.primary),
          const SizedBox(height: 16),
          Text('Enter the OTP sent to $_destination', textAlign: TextAlign.center),
          const SizedBox(height: 8),
          if (_devOtp != null)
            Container(
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(color: AppColors.accent.withValues(alpha: 0.13),
                borderRadius: BorderRadius.circular(12)),
              child: Text('Demo OTP: $_devOtp  (expires in 5 minutes)',
                textAlign: TextAlign.center, style: const TextStyle(fontWeight: FontWeight.bold)),
            ),
          const SizedBox(height: 20),
          TextField(
            controller: _code, keyboardType: TextInputType.number, maxLength: 6,
            textAlign: TextAlign.center,
            decoration: const InputDecoration(labelText: '6-digit OTP',
              prefixIcon: Icon(Icons.pin_outlined)),
            style: const TextStyle(fontSize: 24, letterSpacing: 8),
          ),
          const SizedBox(height: 20),
          PrimaryButton(label: 'Verify', loading: loading, onPressed: _verify),
          TextButton(onPressed: _requestOtp, child: const Text('Resend OTP')),
        ]),
      ),
    );
  }
}
