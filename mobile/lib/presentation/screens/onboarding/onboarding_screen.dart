import 'package:flutter/material.dart';
import '../../../core/constants.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../domain/providers/core_providers.dart';
import '../../widgets/ui.dart';

class OnboardingScreen extends ConsumerStatefulWidget {
  const OnboardingScreen({super.key});

  @override
  ConsumerState<OnboardingScreen> createState() => _OnboardingScreenState();
}

class _OnboardingScreenState extends ConsumerState<OnboardingScreen> {
  final _controller = PageController();
  int _page = 0;

  static const pages = [
    (Icons.search, 'Find your train', 'Search demonstration trains, compare fares and seat availability.'),
    (Icons.event_seat, 'Choose your seat', 'Window or aisle, adjacent seats and segment-aware availability.'),
    (Icons.qr_code_2, 'Ticket in your pocket', 'Pay securely, get a signed QR ticket and view it offline.'),
  ];

  Future<void> _finish() async {
    await ref.read(secureStoreProvider).setOnboarded();
    if (mounted) context.go('/login');
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    body: SafeArea(
      child: Column(children: [
        Align(alignment: Alignment.centerRight,
          child: TextButton(onPressed: _finish, child: const Text('Skip'))),
        Expanded(
          child: PageView.builder(
            controller: _controller,
            onPageChanged: (i) => setState(() => _page = i),
            itemCount: pages.length,
            itemBuilder: (_, i) => Padding(
              padding: const EdgeInsets.all(32),
              child: Column(mainAxisAlignment: MainAxisAlignment.center, children: [
                Icon(pages[i].$1, size: 110, color: AppColors.primary),
                const SizedBox(height: 32),
                Text(pages[i].$2, style: Theme.of(context).textTheme.headlineSmall,
                  textAlign: TextAlign.center),
                const SizedBox(height: 12),
                Text(pages[i].$3, textAlign: TextAlign.center,
                  style: const TextStyle(color: AppColors.muted, fontSize: 15)),
              ]),
            ),
          ),
        ),
        Row(mainAxisAlignment: MainAxisAlignment.center,
          children: List.generate(pages.length, (i) => Container(
            margin: const EdgeInsets.symmetric(horizontal: 4),
            width: i == _page ? 20 : 8, height: 8,
            decoration: BoxDecoration(color: i == _page ? AppColors.primary : Colors.grey.shade300,
              borderRadius: BorderRadius.circular(8)),
          ))),
        const SizedBox(height: 24),
        Padding(
          padding: const EdgeInsets.fromLTRB(24, 0, 24, 24),
          child: PrimaryButton(
            label: _page == pages.length - 1 ? 'Get started' : 'Next',
            onPressed: () {
              if (_page == pages.length - 1) {
                _finish();
              } else {
                _controller.nextPage(duration: const Duration(milliseconds: 300),
                  curve: Curves.easeInOut);
              }
            },
          ),
        ),
      ]),
    ),
  );
}
