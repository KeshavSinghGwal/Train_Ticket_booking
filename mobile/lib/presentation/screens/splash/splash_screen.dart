import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/constants.dart';
import '../../../domain/providers/auth_provider.dart';
import '../../../domain/providers/core_providers.dart';

class SplashScreen extends ConsumerStatefulWidget {
  const SplashScreen({super.key});

  @override
  ConsumerState<SplashScreen> createState() => _SplashScreenState();
}

class _SplashScreenState extends ConsumerState<SplashScreen> with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this, duration: const Duration(milliseconds: 900))..forward();

  @override
  void initState() {
    super.initState();
    _bootstrap();
  }

  Future<void> _bootstrap() async {
    await Future.delayed(const Duration(milliseconds: 900));
    await ref.read(authProvider.notifier).restore();
    if (!mounted) return;
    final onboarded = await ref.read(secureStoreProvider).isOnboarded();
    if (!mounted) return;
    if (ref.read(authProvider).isLoggedIn) {
      context.go('/home');
    } else if (onboarded) {
      context.go('/login');
    } else {
      context.go('/onboarding');
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: AppColors.primary,
    body: Center(
      child: FadeTransition(
        opacity: _controller,
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          Container(
            padding: const EdgeInsets.all(22),
            decoration: BoxDecoration(color: Colors.white.withValues(alpha: 0.12),
              borderRadius: BorderRadius.circular(28)),
            child: const Icon(Icons.train, size: 74, color: Colors.white),
          ),
          const SizedBox(height: 24),
          const Text(appName, style: TextStyle(color: Colors.white, fontSize: 32,
            fontWeight: FontWeight.bold, letterSpacing: 1)),
          const SizedBox(height: 8),
          const Text('Smart journeys, your way', style: TextStyle(color: Colors.white70)),
          const SizedBox(height: 36),
          const SizedBox(width: 28, height: 28, child: CircularProgressIndicator(color: Colors.white)),
        ]),
      ),
    ),
  );
}
