import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

class AppScaffold extends StatelessWidget {
  final String title;
  final Widget child;
  final bool showBottomNav;
  final List<Widget>? actions;
  final Widget? floatingActionButton;

  const AppScaffold({
    super.key, required this.title, required this.child,
    this.showBottomNav = true, this.actions, this.floatingActionButton,
  });

  static int _indexFor(String location) {
    if (location.startsWith('/search') || location.startsWith('/results')) return 1;
    if (location.startsWith('/bookings') || location.startsWith('/pnr') || location.startsWith('/tickets')) return 2;
    if (location.startsWith('/notifications')) return 3;
    if (location.startsWith('/profile') || location.startsWith('/admin')) return 4;
    return 0;
  }

  @override
  Widget build(BuildContext context) {
    final location = GoRouterState.of(context).uri.toString();
    final index = _indexFor(location);
    return Scaffold(
      appBar: AppBar(title: Text(title), actions: actions),
      floatingActionButton: floatingActionButton,
      bottomNavigationBar: showBottomNav
          ? NavigationBar(
              selectedIndex: index,
              onDestinationSelected: (i) => switch (i) {
                0 => context.go('/home'),
                1 => context.go('/search'),
                2 => context.go('/bookings'),
                3 => context.go('/notifications'),
                _ => context.go('/profile'),
              },
              destinations: const [
                NavigationDestination(icon: Icon(Icons.home_outlined), selectedIcon: Icon(Icons.home), label: 'Home'),
                NavigationDestination(icon: Icon(Icons.train_outlined), selectedIcon: Icon(Icons.train), label: 'Search'),
                NavigationDestination(icon: Icon(Icons.confirmation_number_outlined),
                    selectedIcon: Icon(Icons.confirmation_number), label: 'Bookings'),
                NavigationDestination(icon: Icon(Icons.notifications_none),
                    selectedIcon: Icon(Icons.notifications), label: 'Alerts'),
                NavigationDestination(icon: Icon(Icons.person_outline),
                    selectedIcon: Icon(Icons.person), label: 'Profile'),
              ],
            )
          : null,
      body: SafeArea(child: child),
    );
  }
}
