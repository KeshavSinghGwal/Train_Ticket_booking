import '../../core/constants.dart';
import '../../core/network/api_client.dart';
import '../models.dart';

class AuthRepository {
  final ApiClient _api;
  AuthRepository(this._api);

  Future<AuthResponse> login(String identifier, String password) async {
    final json = await _api.post('${Endpoints.auth}/login',
        body: {'identifier': identifier, 'password': password});
    return AuthResponse.fromJson(json);
  }

  Future<Map<String, dynamic>> register({
    required String fullName,
    String? email,
    String? mobile,
    required String password,
  }) async {
    return _api.post('${Endpoints.auth}/register', body: {
      'fullName': fullName,
      'email': email,
      'mobile': mobile,
      'password': password,
    });
  }

  Future<Map<String, dynamic>> requestOtp(String destination, String purpose) =>
      _api.post('${Endpoints.auth}/otp/request',
          body: {'destination': destination, 'purpose': purpose});

  Future<void> verifyOtp(String destination, String code, String purpose) async {
    await _api.post('${Endpoints.auth}/otp/verify', body: {
      'destination': destination, 'code': code, 'purpose': purpose,
    });
  }

  Future<void> forgotPassword(String identifier) =>
      _api.post('${Endpoints.auth}/forgot-password', body: {'identifier': identifier});

  Future<void> resetPassword(String identifier, String otp, String newPassword) =>
      _api.post('${Endpoints.auth}/reset-password', body: {
        'identifier': identifier, 'otp': otp, 'newPassword': newPassword,
      });

  Future<UserProfile> profile() async =>
      UserProfile.fromJson(await _api.get('${Endpoints.auth}/me'));

  Future<void> changePassword(String current, String next) =>
      _api.post('${Endpoints.auth}/change-password',
          body: {'currentPassword': current, 'newPassword': next});

  Future<void> logout() => _api.post('${Endpoints.auth}/logout');

  Future<void> registerDevice(String token) =>
      _api.post('${Endpoints.auth}/devices', body: {'token': token, 'platform': 'ANDROID'});
}
