import 'package:razorpay_flutter/razorpay_flutter.dart';

import '../constants.dart';
import '../../data/models.dart';

/// Opens the real Razorpay TEST checkout when backend keys are configured.
/// In demo mode (no keys) it completes a clearly-labelled simulation without
/// contacting Razorpay or charging money. The secret key never reaches Flutter.
class RazorpayCheckout {
  final Razorpay _razorpay = Razorpay();

  void open({
    required PaymentOrder order,
    required String email,
    required String contact,
    required void Function(String paymentId, String signature) onSuccess,
    required void Function(String message) onError,
  }) {
    if (order.demoMode) {
      final paymentId = 'pay_demo_${DateTime.now().microsecondsSinceEpoch}';
      onSuccess(paymentId, 'demo_$paymentId');
      return;
    }
    _razorpay.on(Razorpay.EVENT_PAYMENT_SUCCESS, (response) {
      onSuccess(response.paymentId ?? '', response.signature ?? '');
    });
    _razorpay.on(Razorpay.EVENT_PAYMENT_ERROR, (response) {
      onError(response.message ?? 'Payment failed');
    });
    _razorpay.on(Razorpay.EVENT_EXTERNAL_WALLET, (response) {
      onError('External wallet selected: ${response.walletName ?? ''}');
    });
    _razorpay.open({
      'key': order.keyId,
      'amount': (order.amount * 100).round(),
      'name': appName,
      'description': 'Ticket ${order.bookingId}',
      'order_id': order.orderId,
      'prefill': {'email': email, 'contact': contact},
      'theme': {'color': '#1B5E3A'},
    });
  }

  void dispose() => _razorpay.clear();
}
