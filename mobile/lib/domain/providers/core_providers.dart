import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/network/api_client.dart';
import '../../core/storage/secure_store.dart';
import '../../data/repositories/admin_repository.dart';
import '../../data/repositories/auth_repository.dart';
import '../../data/repositories/booking_repository.dart';
import '../../data/repositories/notification_repository.dart';
import '../../data/repositories/preference_repository.dart';
import '../../data/repositories/train_repository.dart';
import '../../data/models.dart';

final secureStoreProvider = Provider<SecureStore>((ref) => SecureStore());
final apiClientProvider = Provider<ApiClient>((ref) => ApiClient(ref.read(secureStoreProvider)));

final authRepositoryProvider = Provider<AuthRepository>((ref) => AuthRepository(ref.read(apiClientProvider)));
final trainRepositoryProvider = Provider<TrainRepository>((ref) => TrainRepository(ref.read(apiClientProvider)));
final bookingRepositoryProvider = Provider<BookingRepository>((ref) => BookingRepository(ref.read(apiClientProvider)));
final notificationRepositoryProvider =
    Provider<NotificationRepository>((ref) => NotificationRepository(ref.read(apiClientProvider)));
final preferenceRepositoryProvider =
    Provider<PreferenceRepository>((ref) => PreferenceRepository(ref.read(apiClientProvider)));
final adminRepositoryProvider = Provider<AdminRepository>((ref) => AdminRepository(ref.read(apiClientProvider)));
final stationsProvider = FutureProvider<List<Station>>((ref) => ref.read(trainRepositoryProvider).stations());
