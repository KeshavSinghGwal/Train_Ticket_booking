import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../domain/providers/auth_provider.dart';
import '../../presentation/screens/admin/admin_dashboard_screen.dart';
import '../../presentation/screens/auth/login_screen.dart';
import '../../presentation/screens/auth/otp_screen.dart';
import '../../presentation/screens/auth/register_screen.dart';
import '../../presentation/screens/booking/booking_confirmation_screen.dart';
import '../../presentation/screens/booking/passenger_details_screen.dart';
import '../../presentation/screens/booking/payment_screen.dart';
import '../../presentation/screens/booking/qr_ticket_screen.dart';
import '../../presentation/screens/booking/seat_selection_screen.dart';
import '../../presentation/screens/booking/ticket_wallet_screen.dart';
import '../../presentation/screens/home/home_screen.dart';
import '../../presentation/screens/journeys/alternative_journey_screen.dart';
import '../../presentation/screens/journeys/journey_companion_screen.dart';
import '../../presentation/screens/notifications/notifications_screen.dart';
import '../../presentation/screens/onboarding/onboarding_screen.dart';
import '../../presentation/screens/profile/profile_screen.dart';
import '../../presentation/screens/profile/saved_routes_screen.dart';
import '../../presentation/screens/bookings/cancellation_screen.dart';
import '../../presentation/screens/bookings/my_bookings_screen.dart';
import '../../presentation/screens/bookings/pnr_enquiry_screen.dart';
import '../../presentation/screens/bookings/waitlist_screen.dart';
import '../../presentation/screens/search/search_results_screen.dart';
import '../../presentation/screens/search/train_details_screen.dart';
import '../../presentation/screens/search/train_search_screen.dart';
import '../../presentation/screens/splash/splash_screen.dart';

GoRouter createRouter(WidgetRef ref) {
  return GoRouter(
    initialLocation: '/splash',
    refreshListenable: authChangeNotifier,
    redirect: (context, state) {
      final loggedIn = ref.read(authProvider).isLoggedIn;
      final location = state.matchedLocation;
      final public = location == '/splash' || location == '/onboarding' ||
          location == '/login' || location == '/register' || location == '/otp';
      if (!loggedIn && !public) return '/login';
      if (loggedIn && (location == '/login' || location == '/register' ||
          location == '/otp' || location == '/splash' || location == '/onboarding')) {
        return '/home';
      }
      return null;
    },
    routes: [
      GoRoute(path: '/splash', builder: (_, __) => const SplashScreen()),
      GoRoute(path: '/onboarding', builder: (_, __) => const OnboardingScreen()),
      GoRoute(path: '/login', builder: (_, __) => const LoginScreen()),
      GoRoute(path: '/register', builder: (_, __) => const RegisterScreen()),
      GoRoute(path: '/otp', builder: (_, __) => const OtpScreen()),
      GoRoute(path: '/home', builder: (_, __) => const HomeScreen()),
      GoRoute(path: '/search', builder: (_, __) => const TrainSearchScreen()),
      GoRoute(path: '/results', builder: (_, __) => const SearchResultsScreen()),
      GoRoute(path: '/trains/:id', builder: (ctx, state) => TrainDetailsScreen(
        trainId: int.parse(state.pathParameters['id'] ?? '0'))),
      GoRoute(path: '/seats', builder: (_, __) => const SeatSelectionScreen()),
      GoRoute(path: '/passengers', builder: (_, __) => const PassengerDetailsScreen()),
      GoRoute(path: '/payment', builder: (_, __) => const PaymentScreen()),
      GoRoute(path: '/confirmation', builder: (_, __) => const BookingConfirmationScreen()),
      GoRoute(path: '/ticket/:pnr', builder: (ctx, state) => QrTicketScreen(
        pnr: state.pathParameters['pnr'] ?? '')),
      GoRoute(path: '/tickets', builder: (_, __) => const TicketWalletScreen()),
      GoRoute(path: '/bookings', builder: (_, __) => const MyBookingsScreen()),
      GoRoute(path: '/pnr', builder: (_, __) => const PnrEnquiryScreen()),
      GoRoute(path: '/cancel/:id', builder: (ctx, state) => CancellationScreen(
        bookingId: int.parse(state.pathParameters['id'] ?? '0'))),
      GoRoute(path: '/waitlist/:id', builder: (ctx, state) => WaitlistScreen(
        bookingId: int.parse(state.pathParameters['id'] ?? '0'))),
      GoRoute(path: '/alternatives', builder: (_, __) => const AlternativeJourneyScreen()),
      GoRoute(path: '/journey/:id', builder: (ctx, state) => JourneyCompanionScreen(
        bookingId: int.parse(state.pathParameters['id'] ?? '0'))),
      GoRoute(path: '/notifications', builder: (_, __) => const NotificationsScreen()),
      GoRoute(path: '/profile', builder: (_, __) => const ProfileScreen()),
      GoRoute(path: '/saved-routes', builder: (_, __) => const SavedRoutesScreen()),
      GoRoute(path: '/admin', builder: (_, __) => const AdminDashboardScreen()),
    ],
    errorBuilder: (_, state) => Scaffold(
      appBar: AppBar(title: const Text('Page not found')),
      body: Center(child: Text('No route for ${state.uri}')),
    ),
  );
}
