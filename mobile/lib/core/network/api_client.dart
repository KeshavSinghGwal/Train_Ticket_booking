import 'package:dio/dio.dart';

import '../api_exception.dart';
import '../constants.dart';
import '../storage/secure_store.dart';

class ApiClient {
  final Dio _dio;
  final SecureStore store;

  ApiClient(this.store)
      : _dio = Dio(BaseOptions(
          baseUrl: resolvedBaseUrl(),
          connectTimeout: const Duration(seconds: 15),
          receiveTimeout: const Duration(seconds: 20),
          headers: {'Content-Type': 'application/json'},
        )) {
    _dio.interceptors.add(InterceptorsWrapper(
      onRequest: (options, handler) async {
        final token = await store.accessToken();
        if (token != null && token.isNotEmpty) {
          options.headers['Authorization'] = 'Bearer $token';
        }
        handler.next(options);
      },
    ));
  }

  Future<Map<String, dynamic>> get(String path, {Map<String, dynamic>? queryParameters}) =>
      _request(() => _dio.get(path, queryParameters: queryParameters));

  Future<Map<String, dynamic>> post(String path, {
    Object? body,
    Map<String, dynamic>? headers,
    Map<String, dynamic>? queryParameters,
  }) => _request(() => _dio.post(path, data: body,
      queryParameters: queryParameters, options: Options(headers: headers)));

  Future<Map<String, dynamic>> put(String path, {Object? body}) =>
      _request(() => _dio.put(path, data: body));

  Future<Map<String, dynamic>> delete(String path) =>
      _request(() => _dio.delete(path));

  Future<Map<String, dynamic>> postRaw(String path, String body,
      {Map<String, dynamic>? headers}) =>
      _request(() => _dio.post(path,
          data: body,
          options: Options(headers: {...?headers, 'Content-Type': 'text/plain'})));

  Future<Map<String, dynamic>> _request(Future<Response<dynamic>> Function() call) async {
    try {
      final response = await call();
      final data = response.data;
      if (data is Map<String, dynamic>) return data;
      if (data is Map) return Map<String, dynamic>.from(data);
      if (data == null) return {};
      return {'value': data};
    } on DioException catch (e) {
      throw _mapError(e);
    }
  }

  ApiException _mapError(DioException e) {
    final data = e.response?.data;
    String message = 'Network error. Check your connection and try again.';
    String? code;
    if (data is Map) {
      message = data['message']?.toString() ?? message;
      code = data['code']?.toString();
    } else if (e.type == DioExceptionType.connectionTimeout) {
      message = 'Connection timed out. Is the backend running?';
    }
    if (e.response?.statusCode == 401) {
      message = 'Session expired. Please log in again.';
    }
    return ApiException(message, statusCode: e.response?.statusCode, code: code);
  }
}
