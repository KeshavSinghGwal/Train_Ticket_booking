import '../../core/constants.dart';
import '../../core/network/api_client.dart';
import '../models.dart';

class AdminRepository {
  final ApiClient _api;
  AdminRepository(this._api);

  Future<AdminStats> stats() async =>
      AdminStats.fromJson(await _api.get('${Endpoints.admin}/stats'));

  Future<ApiPage<Booking>> bookings() async {
    final json = await _api.get('${Endpoints.admin}/bookings', queryParameters: {'size': 50});
    return parsePage(json, Booking.fromJson);
  }

  Future<List<dynamic>> list(String resource) async {
    final json = await _api.get('${Endpoints.admin}/$resource');
    final raw = json['value'];
    return raw is List ? raw : <dynamic>[];
  }

  Future<void> reportDisruption(Map<String, dynamic> body) =>
      _api.post('${Endpoints.admin}/disruptions', body: body);
}
