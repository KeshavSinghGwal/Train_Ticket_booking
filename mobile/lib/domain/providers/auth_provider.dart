import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api_exception.dart';
import '../../data/models.dart';
import 'core_providers.dart';

/// Bumped whenever login/logout changes session state so GoRouter refreshes.
final authChangeNotifier = ValueNotifier<int>(0);

class AuthState {
  final AuthResponse? auth;
  final UserProfile? profile;
  final bool loading;
  final String? error;

  const AuthState({this.auth, this.profile, this.loading = false, this.error});

  AuthState copyWith({AuthResponse? auth, UserProfile? profile, bool? loading, String? error}) => AuthState(
    auth: auth ?? this.auth,
    profile: profile ?? this.profile,
    loading: loading ?? this.loading,
    error: error,
  );

  bool get isLoggedIn => auth != null;
  bool get isAdmin => auth?.isAdmin ?? false;
}

class AuthNotifier extends Notifier<AuthState> {
  @override
  AuthState build() => const AuthState();

  Future<void> restore() async {
    final store = ref.read(secureStoreProvider);
    final token = await store.accessToken();
    if (token == null || token.isEmpty) return;
    try {
      final profile = await ref.read(authRepositoryProvider).profile();
      state = AuthState(auth: AuthResponse(
        accessToken: token,
        refreshToken: await store.refreshToken() ?? '',
        tokenType: 'Bearer',
        userId: profile.id,
        fullName: profile.fullName,
        roles: profile.roles,
        verified: profile.verified,
      ), profile: profile);
    } catch (_) {
      await store.clearTokens();
      state = const AuthState();
    }
  }

  Future<String?> login(String identifier, String password) async {
    state = state.copyWith(loading: true, error: null);
    try {
      final auth = await ref.read(authRepositoryProvider).login(identifier, password);
      await ref.read(secureStoreProvider).saveTokens(
        access: auth.accessToken, refresh: auth.refreshToken);
      state = AuthState(auth: auth, loading: false);
      authChangeNotifier.value++;
      await loadProfile();
      return null;
    } on ApiException catch (e) {
      state = state.copyWith(loading: false, error: e.message);
      return e.message;
    }
  }

  Future<String?> register({
    required String fullName, required String? email, required String? mobile,
    required String password,
  }) async {
    state = state.copyWith(loading: true, error: null);
    try {
      await ref.read(authRepositoryProvider).register(
        fullName: fullName, email: email, mobile: mobile, password: password);
      state = state.copyWith(loading: false);
      return null;
    } on ApiException catch (e) {
      state = state.copyWith(loading: false, error: e.message);
      return e.message;
    }
  }

  Future<String?> verifyOtp(String destination, String code) async {
    state = state.copyWith(loading: true, error: null);
    try {
      await ref.read(authRepositoryProvider).verifyOtp(destination, code, 'VERIFY');
      state = state.copyWith(loading: false);
      await loadProfile();
      return null;
    } on ApiException catch (e) {
      state = state.copyWith(loading: false, error: e.message);
      return e.message;
    }
  }

  Future<void> loadProfile() async {
    if (!state.isLoggedIn) return;
    try {
      state = state.copyWith(profile: await ref.read(authRepositoryProvider).profile());
    } catch (_) {}
  }

  Future<void> updateProfile(UserProfile profile) =>
      Future.sync(() => state = state.copyWith(profile: profile));

  Future<void> logout() async {
    try { await ref.read(authRepositoryProvider).logout(); } catch (_) {}
    await ref.read(secureStoreProvider).clearTokens();
    state = const AuthState();
    authChangeNotifier.value++;
  }
}

final authProvider = NotifierProvider<AuthNotifier, AuthState>(AuthNotifier.new);
