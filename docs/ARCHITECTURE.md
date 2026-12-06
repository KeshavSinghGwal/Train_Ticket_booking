# Architecture and concurrency strategy

## Layered backend

```
HTTP request
  → Spring Security filter chain (RateLimitFilter → JwtAuthenticationFilter → AuthorizationFilter)
  → Controller (thin: validation + DTO in/out)
  → Service (business rules, @Transactional boundaries)
  → Repository (Spring Data JPA / JPQL / @Lock)
  → PostgreSQL
```

Packages: `controller`, `service`, `repository`, `entity`, `dto`, `security`, `config`, `exception`, `validation`, `integration`, `scheduler`, `util`.

JPA entities are never returned by customer controllers; DTO records are used everywhere (admin endpoints also use dedicated DTOs such as `AdminUserDto` so password hashes are never serialised).

## Concurrency strategy (explicit)

**Booking workflow has two phases:**

1. **Hold phase** — `POST /api/bookings` selects available seats using a read query over `seat_reservations` (HOLD + CONFIRMED rows overlapping the `[boardingStopNo, deboardingStopNo)` segment) and writes short-lived `HOLD` rows with `expires_at`. No long lock is held while the user is at checkout.
2. **Confirmation phase** — `POST /api/payments/verify` re-validates under a transaction:
   * `SeatAllocationService.confirmSeats` calls `SeatReservationRepository.lockSeats`, a **PESSIMISTIC_WRITE** lock on the physical seat rows, ordered by id to avoid deadlocks.
   * It re-checks the hold has not expired and that no other `CONFIRMED` reservation overlaps the same date and segment.
   * The PostgreSQL **exclusion constraint** on `seat_reservations` is the final line of defence:
     ```sql
     EXCLUDE USING gist (
       seat_id WITH =,
       journey_date WITH =,
       int4range(boarding_stop_no, deboarding_stop_no, '[)') WITH &&
     ) WHERE (status = 'CONFIRMED')
     ```
     It makes it *impossible* for two confirmed reservations to overlap for the same physical seat and date, even if application logic is bypassed.
   * Payment verification is idempotent: a `CAPTURED` payment for an already `CONFIRMED` booking returns the stored result; duplicate webhook events are discarded via `payment_events(event_id, event_type)` unique key.

**Why pessimistic locking here?** Contention is on a small, well-defined set of rows (a handful of seats), and the critical section is short. Pessimistic locks give deterministic serialisation and avoid retry loops under contention. Optimistic locking would be preferable for high-volume, low-contention aggregates such as `payments` and `bookings` status fields; those are protected by explicit state-machine transitions and unique keys instead.

**Why holds?** Without holds, two users could both see the same seat as available. Holds reserve it temporarily (configurable `SEAT_HOLD_MINUTES`, default 10). `SeatHoldCleanupJob` runs every `SEAT_HOLD_SWEEP_MS` (default 30 s) and releases expired holds, cancels the associated pending booking and triggers waitlist promotion. A failed payment releases the hold synchronously.

## Transaction boundaries

* `BookingService.create` — one transaction for fare calculation, seat selection, booking + holds + passengers.
* `PaymentService.verify` — one transaction for payment status, seat confirmation, booking status and notifications.
* `CancellationService.cancel` — one transaction for status change, seat release, refund record and waitlist promotion.
* `WaitlistService.promoteFor` — one transaction per promoted entry.
* Read-only services use `@Transactional(readOnly = true)`.

## Notifications

`NotificationService` always persists a row in `notifications`, then — when `app.firebase-enabled=true` — fans out to every token in `device_tokens` via Firebase Admin `FirebaseMessaging`. FCM is a **delivery channel only**, never an authentication mechanism.

## Alternative journeys

`AlternativeJourneyService` builds all directed legs from train stops, then runs a depth-limited DFS from source to destination. A leg may follow another only when the transfer wait (including overnight handling) is at least `app.min-connection-buffer-minutes`. Results with fewer than two legs are discarded; only realistic connections are returned.

## Flutter layering

```
presentation/screens/*  → domain/providers (Riverpod) → data/repositories → core/network/ApiClient → backend
                                   ↓
                          data/models.dart (typed JSON parsing)
```

Dio attaches the access token from Flutter Secure Storage; screens never embed backend data. Offline QR tickets are stored via SharedPreferences.
