import '../../core/constants.dart';
import '../../core/network/api_client.dart';
import '../models.dart';

class PreferenceRepository {
  final ApiClient _api;
  PreferenceRepository(this._api);

  Future<UserProfile> savePreferences(Map<String, dynamic> body) async =>
      UserProfile.fromJson(await _api.put(Endpoints.preferences, body: body));

  Future<UserProfile> saveRoute(Map<String, dynamic> body) async =>
      UserProfile.fromJson(await _api.post('${Endpoints.preferences}/routes', body: body));

  Future<UserProfile> deleteRoute(int id) async =>
      UserProfile.fromJson(await _api.delete('${Endpoints.preferences}/routes/$id'));

  Future<UserProfile> addPassenger(Map<String, dynamic> body) async =>
      UserProfile.fromJson(await _api.post('${Endpoints.preferences}/passengers', body: body));

  Future<UserProfile> deletePassenger(int id) async =>
      UserProfile.fromJson(await _api.delete('${Endpoints.preferences}/passengers/$id'));
}
