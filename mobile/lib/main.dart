import 'package:firebase_core/firebase_core.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'core/notifications/fcm_service.dart';
import 'core/routing/app_router.dart';
import 'core/theme.dart';
import 'domain/providers/auth_provider.dart';
import 'domain/providers/ticket_store.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final prefs = await SharedPreferences.getInstance();
  try {
    await Firebase.initializeApp();
    await FcmService.initialize();
  } catch (e) {
    // Firebase credentials are optional for the local demonstration build.
    // ignore: avoid_print
    print('Firebase unavailable (demo mode): $e');
  }
  runApp(ProviderScope(
    overrides: [
      sharedPreferencesProvider.overrideWithValue(prefs),
      ticketStoreProvider.overrideWithValue(TicketStore(prefs)),
    ],
    child: const BookByOwnApp(),
  ));
}

class BookByOwnApp extends ConsumerStatefulWidget {
  const BookByOwnApp({super.key});

  @override
  ConsumerState<BookByOwnApp> createState() => _BookByOwnAppState();
}

class _BookByOwnAppState extends ConsumerState<BookByOwnApp> {
  late final GoRouterProviderHolder _holder;

  @override
  void initState() {
    super.initState();
    _holder = GoRouterProviderHolder(createRouter(ref));
  }

  @override
  Widget build(BuildContext context) {
    ref.listen(authProvider, (_, __) => _holder.router.refresh());
    return MaterialApp.router(
      title: 'Book By Own',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.light(),
      routerConfig: _holder.router,
    );
  }
}

/// Simple holder so the router is created only once.
class GoRouterProviderHolder {
  final GoRouter router;
  const GoRouterProviderHolder(this.router);
}
