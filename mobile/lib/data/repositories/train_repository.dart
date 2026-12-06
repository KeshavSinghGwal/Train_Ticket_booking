import '../../core/constants.dart';
import '../../core/network/api_client.dart';
import '../models.dart';

class TrainRepository {
  final ApiClient _api;
  TrainRepository(this._api);

  Future<List<Station>> stations() async {
    final response = await _api.get(Endpoints.stations);
    final raw = response['value'] ?? response['content'] ?? response['stations'];
    if (raw is List) return raw.map((e) => Station.fromJson(Map<String, dynamic>.from(e as Map))).toList();
    return [];
  }

  Future<List<Station>> searchStations(String query) async {
    final response = await _api.get('${Endpoints.stations}/search', queryParameters: {'q': query});
    final raw = response['value'] ?? response['content'];
    if (raw is List) return raw.map((e) => Station.fromJson(Map<String, dynamic>.from(e as Map))).toList();
    return [];
  }

  Future<ApiPage<TrainSearchResult>> searchTrains({
    required String from,
    required String to,
    required String date,
    String classCode = '',
    String sortBy = 'departure',
    String sortDir = 'asc',
    int page = 0,
    int size = 20,
  }) async {
    final json = await _api.get('${Endpoints.trains}/search', queryParameters: {
      'from': from,
      'to': to,
      'date': date,
      if (classCode.isNotEmpty) 'classCode': classCode,
      'sortBy': sortBy,
      'sortDir': sortDir,
      'page': page,
      'size': size,
    });
    return parsePage(json, TrainSearchResult.fromJson);
  }

  Future<TrainDetails> details(int trainId, {String? date, String? from, String? to}) async {
    final json = await _api.get('${Endpoints.trains}/$trainId', queryParameters: {
      if (date != null) 'date': date,
      if (from != null) 'from': from,
      if (to != null) 'to': to,
    });
    return TrainDetails.fromJson(json);
  }

  Future<SeatMap> seatMap(int trainId, String date, String from, String to, String classCode) async {
    final json = await _api.get('${Endpoints.trains}/$trainId/seats', queryParameters: {
      'date': date, 'from': from, 'to': to, 'classCode': classCode,
    });
    return SeatMap.fromJson(json);
  }

  Future<List<AlternativeJourney>> alternatives(String from, String to, String date,
      String classCode) async {
    final json = await _api.post('${Endpoints.alternatives}/search', body: {
      'from': from, 'to': to, 'date': date, 'classCode': classCode, 'maxResults': 5,
    });
    final raw = json['value'] ?? json['content'];
    if (raw is List) {
      return raw.map((e) => AlternativeJourney.fromJson(Map<String, dynamic>.from(e as Map))).toList();
    }
    return [];
  }
}
