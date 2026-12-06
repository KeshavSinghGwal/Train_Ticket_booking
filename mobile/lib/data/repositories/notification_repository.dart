import '../../core/constants.dart';
import '../../core/network/api_client.dart';
import '../models.dart';

class NotificationRepository {
  final ApiClient _api;
  NotificationRepository(this._api);

  Future<ApiPage<AppNotification>> list({int page = 0, int size = 30}) async {
    final json = await _api.get(Endpoints.notifications, queryParameters: {'page': page, 'size': size});
    return parsePage(json, AppNotification.fromJson);
  }

  Future<void> markRead(int id) => _api.post('${Endpoints.notifications}/$id/read');
}
