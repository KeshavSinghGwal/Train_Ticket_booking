# Important API flows

Swagger: `http://localhost:8080/swagger-ui.html`

## 1. Register → verify → login

```mermaid
sequenceDiagram
    participant App as Flutter
    participant API as Spring Boot
    participant DB as PostgreSQL
    App->>API: POST /api/auth/register {fullName,email,password,mobile}
    API->>DB: INSERT user (BCrypt hash), role ROLE_USER
    API->>DB: INSERT otp_codes (BCrypt hash of OTP)
    API-->>App: userId + devOtp (demo mode)
    App->>API: POST /api/auth/otp/verify {destination,code,purpose=VERIFY}
    API->>DB: verify hash, expiry, attempts; set verified=true
    App->>API: POST /api/auth/login {identifier,password}
    API-->>App: access JWT + refresh JWT
```

## 2. Search → hold → pay → QR

```mermaid
sequenceDiagram
    participant App as Flutter
    participant API as Spring Boot
    participant DB as PostgreSQL
    App->>API: GET /api/trains/search?from=NDLS&to=JP&date=...&classCode=3A
    API->>DB: trains serving both stations, stops, schedules, seat counts, fare rules
    API-->>App: page of results (sorted, itemised fare)
    App->>API: GET /api/trains/{id}/seats?date&from&to&classCode
    App->>API: POST /api/bookings {trainId,date,passengers,preferences}
    API->>DB: BEGIN; allocate seats; INSERT booking(PNR) + HOLD reservations; COMMIT
    API-->>App: booking PNR, pending status
    App->>API: POST /api/payments/orders/{bookingId}
    API-->>App: orderId + public key (demo order when no keys)
    App->>App: Razorpay TEST checkout (or labelled simulation)
    App->>API: POST /api/payments/verify {orderId,paymentId,signature}
    API->>DB: verify HMAC; lock seats; re-check overlaps; CONFIRMED; notify
    API-->>App: CAPTURED
    App->>API: GET /api/tickets/{pnr}/qr
    API-->>App: signed JWT payload + base64 PNG
    App->>App: save ticket JSON + PNG offline
```

## 3. Cancellation → refund → waitlist promotion

```mermaid
sequenceDiagram
    participant App as Flutter
    participant API as Spring Boot
    App->>API: GET /api/bookings/{id}/refund-quote
    API-->>App: itemised refund rule, fee, estimated refund
    App->>API: POST /api/bookings/{id}/cancel?reason=...
    API->>API: state machine CONFIRMED→CANCELLED; release seats
    API->>API: calculate refund, call Razorpay refund (or demo), notify
    API->>API: WaitlistService.promoteFor(train,date,class)
    API-->>App: refund status + message
```

## 4. Disruption recovery

```mermaid
sequenceDiagram
    participant Admin as Admin dashboard
    participant API as Spring Boot
    participant FCM as Firebase
    Admin->>API: POST /api/admin/disruptions {trainId,date,type,delay,reason}
    API->>API: update schedule status; find affected bookings
    API->>FCM: notify each customer (persisted + push)
    API->>API: find alternative connecting journeys
    API-->>Admin: affected count + alternatives
```

## 5. Webhook

`POST /api/webhooks/razorpay` with `X-Razorpay-Signature`.
Signature = `HMAC_SHA256(raw_body, webhook_secret)`; verified in constant time. Events are recorded with a unique `(event_id, event_type)` key before processing, so replays are no-ops. `payment.captured`, `payment.failed` and `refund.processed` are handled.

## Quick curl

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"identifier":"user@bookbyown.com","password":"User@1234"}' | jq -r .accessToken)

curl -H "Authorization: Bearer $TOKEN" \
  "localhost:8080/api/trains/search?from=NDLS&to=JP&date=$(date -d tomorrow +%F)"
```
