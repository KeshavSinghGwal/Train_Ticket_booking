# Razorpay TEST-mode integration

## Backend

1. Create a Razorpay account and switch to **Test Mode**.
2. Copy `.env.example` → `.env` and set:
   ```dotenv
   RAZORPAY_KEY_ID=rzp_test_xxxxxxxxxxxx
   RAZORPAY_KEY_SECRET=<test secret>
   RAZORPAY_WEBHOOK_SECRET=<webhook secret>
   ```
3. `POST /api/payments/orders/{bookingId}` creates an order through `RazorpayClient.orders.create` with amount in paise and the PNR as receipt. The public key ID is returned to Flutter; the secret never leaves the backend.
4. `POST /api/payments/verify` verifies `HMAC_SHA256(order_id + '|' + payment_id, key_secret)` in constant time, then confirms the booking. Replays are no-ops.
5. Configure a webhook in the Razorpay dashboard:
   * URL: `https://your-host/api/webhooks/razorpay`
   * Events: `payment.captured`, `payment.failed`, `refund.processed`
   * Secret: the same `RAZORPAY_WEBHOOK_SECRET`.
   For local testing use a tunnel (ngrok/cloudflared).

## Flutter

* `razorpay_flutter` opens the checkout with the order ID and public key from the backend.
* When `DEMO_MODE=true` and no keys are configured, `CreateOrderResponse.demoMode=true` and the app uses a clearly-labelled simulated checkout: `paymentId=pay_demo_*`, `signature=demo_pay_demo_*`. The backend accepts this signature **only** for orders whose ID starts with `order_demo_` and only while demo mode is enabled.
* No secret key is ever bundled in the app.

## Refunds

`CancellationService` calls `RazorpayClient.refunds.create` with the captured payment ID and the backend-calculated refund amount. In demo mode the refund is recorded as `PROCESSED` with a `demo_refund_*` reference.

## Idempotency

* Payment orders: `payments.idempotency_key` unique; header `Idempotency-Key` or default `order-booking-{id}`.
* Checkout verification: `CAPTURED` payment + `CONFIRMED` booking returns the stored result.
* Webhooks: `payment_events(event_id, event_type)` unique key, checked before processing.
