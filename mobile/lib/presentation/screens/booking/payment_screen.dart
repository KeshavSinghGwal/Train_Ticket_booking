import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/constants.dart';
import '../../../core/payment/razorpay_checkout.dart';
import '../../../data/models.dart';
import '../../../domain/providers/auth_provider.dart';
import '../../../domain/providers/booking_provider.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

class PaymentScreen extends ConsumerStatefulWidget {
  const PaymentScreen({super.key});
  @override
  ConsumerState<PaymentScreen> createState() => _PaymentScreenState();
}

class _PaymentScreenState extends ConsumerState<PaymentScreen> {
  late Future<PaymentOrder> _orderFuture;
  late RazorpayCheckout _checkout;
  bool _verifying = false;

  @override
  void initState() {
    super.initState();
    _checkout = RazorpayCheckout();
    final booking = ref.read(bookingDraftProvider).booking;
    if (booking == null) {
      _orderFuture = Future.error('No pending booking found');
    } else {
      _orderFuture = ref.read(bookingRepositoryProvider).createOrder(booking.id).then((order) {
        ref.read(bookingDraftProvider.notifier).setOrder(order);
        return order;
      });
    }
  }

  @override
  void dispose() { _checkout.dispose(); super.dispose(); }

  Future<void> _pay(PaymentOrder order) async {
    final booking = ref.read(bookingDraftProvider).booking;
    final profile = ref.read(authProvider).profile;
    if (booking == null) return;
    setState(() => _verifying = true);
    _checkout.open(
      order: order,
      email: profile?.email ?? '',
      contact: profile?.mobile ?? '',
      onSuccess: (paymentId, signature) async {
        try {
          await ref.read(bookingRepositoryProvider).verifyPayment(
            bookingId: booking.id, orderId: order.orderId,
            paymentId: paymentId, signature: signature);
          ref.read(bookingDraftProvider.notifier).setBooking(
              await ref.read(bookingRepositoryProvider).byId(booking.id));
          if (mounted) {
            showSuccess(context, 'Payment confirmed');
            context.go('/confirmation');
          }
        } catch (e) {
          if (mounted) showError(context, e);
        } finally {
          if (mounted) setState(() => _verifying = false);
        }
      },
      onError: (message) async {
        if (mounted) showError(context, message);
        try {
          await ref.read(bookingRepositoryProvider).simulateFailure(order.orderId);
          if (mounted) showSuccess(context, 'Seat hold released after failure');
        } catch (_) {}
        if (mounted) setState(() => _verifying = false);
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    final booking = ref.watch(bookingDraftProvider).booking;
    return AppScaffold(
      title: 'Payment',
      showBottomNav: false,
      child: FutureBuilder<PaymentOrder>(
        future: _orderFuture,
        builder: (context, snapshot) {
          if (snapshot.connectionState == ConnectionState.waiting) {
            return const LoadingView(message: 'Creating secure payment order...');
          }
          if (snapshot.hasError || !snapshot.hasData) {
            return ErrorView(message: snapshot.error?.toString() ?? 'Order unavailable',
              onRetry: () => setState(() {
                _orderFuture = ref.read(bookingRepositoryProvider)
                    .createOrder(booking!.id);
              }));
          }
          final order = snapshot.data!;
          return ListView(padding: const EdgeInsets.all(20), children: [
            Card(child: Padding(padding: const EdgeInsets.all(18), child: Column(
              crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text('Booking ${booking?.pnr ?? ''}',
                  style: Theme.of(context).textTheme.titleLarge),
                const SizedBox(height: 12),
                InfoRow('Base fare', '₹${booking?.fare.baseFare.toStringAsFixed(2) ?? '0'}'),
                InfoRow('Taxes', '₹${booking?.fare.tax.toStringAsFixed(2) ?? '0'}'),
                InfoRow('Service fee', '₹${booking?.fare.serviceFee.toStringAsFixed(2) ?? '0'}'),
                const Divider(),
                InfoRow('Payable', '₹${order.amount.toStringAsFixed(2)}'),
              ]))),
            if (order.demoMode)
              const DemoBanner(text: 'DEMO PAYMENT: no real money is charged. Razorpay TEST checkout opens when backend keys are configured.')
            else
              const DemoBanner(text: 'Razorpay TEST mode. Only the public key ID is sent to the app; the secret stays on the backend.'),
            const SizedBox(height: 24),
            PrimaryButton(
              label: 'Pay ₹${order.amount.toStringAsFixed(0)}',
              icon: Icons.payment,
              loading: _verifying,
              onPressed: () => _pay(order),
            ),
            const SizedBox(height: 12),
            OutlinedButton.icon(
              onPressed: () async {
                await ref.read(bookingRepositoryProvider).simulateFailure(order.orderId);
                if (mounted) {
                  showSuccess(context, 'Failure simulated; held seats released');
                  context.go('/bookings');
                }
              },
              icon: const Icon(Icons.error_outline),
              label: const Text('Simulate payment failure'),
            ),
            const SizedBox(height: 16),
            const Text('Payment verification is idempotent. A failed payment never leaves seats held.',
              style: TextStyle(color: AppColors.muted, fontSize: 12)),
          ]);
        },
      ),
    );
  }
}
