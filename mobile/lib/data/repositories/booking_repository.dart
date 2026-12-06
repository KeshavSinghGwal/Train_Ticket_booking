import '../../core/constants.dart';
import '../../core/network/api_client.dart';
import '../models.dart';

class BookingRepository {
  final ApiClient _api;
  BookingRepository(this._api);

  Future<Booking> createBooking(Map<String, dynamic> request) async =>
      Booking.fromJson(await _api.post(Endpoints.bookings, body: request));

  Future<Booking> joinWaitlist(Map<String, dynamic> request) async =>
      Booking.fromJson(await _api.post(Endpoints.waitlist, body: request));

  Future<Booking> byId(int id) async =>
      Booking.fromJson(await _api.get('${Endpoints.bookings}/$id'));

  Future<Booking> byPnr(String pnr) async =>
      Booking.fromJson(await _api.get('${Endpoints.bookings}/pnr/$pnr'));

  Future<ApiPage<Booking>> myBookings({int page = 0, int size = 20}) async {
    final json = await _api.get(Endpoints.bookings, queryParameters: {'page': page, 'size': size});
    return parsePage(json, Booking.fromJson);
  }

  Future<PaymentOrder> createOrder(int bookingId) async =>
      PaymentOrder.fromJson(await _api.post('${Endpoints.payments}/orders/$bookingId'));

  Future<void> verifyPayment({
    required int bookingId,
    required String orderId,
    required String paymentId,
    required String signature,
  }) async {
    await _api.post('${Endpoints.payments}/verify', body: {
      'bookingId': bookingId,
      'razorpayOrderId': orderId,
      'razorpayPaymentId': paymentId,
      'signature': signature,
    });
  }

  Future<void> simulateFailure(String orderId) =>
      _api.post('${Endpoints.payments}/demo/failure', body: {'orderId': orderId});

  Future<RefundQuote> refundQuote(int bookingId) async =>
      RefundQuote.fromJson(await _api.get('${Endpoints.bookings}/$bookingId/refund-quote'));

  Future<CancellationResult> cancel(int bookingId, String reason) async =>
      CancellationResult.fromJson(await _api.post('${Endpoints.bookings}/$bookingId/cancel',
          queryParameters: {'reason': reason}));

  Future<WaitlistStatus> waitlistStatus(int bookingId) async =>
      WaitlistStatus.fromJson(await _api.get('${Endpoints.waitlist}/$bookingId'));

  Future<QrTicket> ticket(String pnr) async =>
      QrTicket.fromJson(await _api.get('${Endpoints.tickets}/$pnr/qr'));

  Future<Map<String, dynamic>> verifyTicket(String payload) =>
      _api.post('${Endpoints.tickets}/verify', body: {'payload': payload});

  Future<JourneyCompanion> companion(int bookingId) async =>
      JourneyCompanion.fromJson(await _api.get('${Endpoints.journeys}/$bookingId/companion'));
}
