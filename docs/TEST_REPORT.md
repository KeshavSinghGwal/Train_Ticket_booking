# Test report

## Backend — `./mvnw -pl backend test`

**Result: 38 tests run, 0 failures, 0 errors, 1 skipped** (skipped = Testcontainers integration test when Docker is unavailable).

| Test class | Tests | Coverage |
|---|---|---|
| `AuthServiceTest` | 5 | registration + BCrypt hashing, duplicate email, login success, bad password, lockout after repeated failures |
| `OtpServiceTest` | 5 | hash-only storage, valid verification, expiry, retry limit, failed-attempt counter |
| `SeatAllocationServiceTest` | 6 | adjacent group allocation, window preference, occupied-seat exclusion, insufficient runs, insufficient seats, hold confirmation under lock + expired hold rejection |
| `FareServiceTest` | 2 | itemised fare (base/tax/fee), cancellation refund rule |
| `PaymentServiceTest` | 5 | idempotent order creation, invalid signature → FAILED + notification, valid signature confirms once, webhook signature rejection, duplicate webhook event |
| `CancellationServiceTest` | 2 | refund processing + seat release + waitlist promotion, already-cancelled guard |
| `WaitlistServiceTest` | 2 | promotion assigns seats and notifies, entry stays ACTIVE when no seat is available |
| `DisruptionServiceTest` | 1 | affected bookings notified, alternatives attached, schedule status updated |
| `BookingAuthorizationTest` | 4 | owner access, cross-user 403, admin override, role authorities |
| `AlternativeJourneyServiceTest` | 2 | valid 2-leg connection with 50-minute transfer, rejection when shorter than the 45-minute buffer |
| `BookingStateMachineTest` | 3 | valid transitions, invalid transition, idempotent same-state |
| `BookingConcurrencyIntegrationTest` | 1 skipped locally | **Docker/PostgreSQL**: 6 concurrent booking holds get 6 distinct seats; 6 concurrent payment verifications confirm exactly once |

Run the integration test on a machine with Docker:

```bash
./mvnw -pl backend test -Dtest=BookingConcurrencyIntegrationTest
```

## Flutter — `cd mobile && flutter test`

**Result: 1/1 passed** — widget smoke test for the shared loading view.

`flutter analyze` reports no errors; remaining messages are lint infos (async context use) and are non-blocking.

## Manual end-to-end verification performed

* Boot with PostgreSQL 17: Flyway V1/V2/V3 applied, Hibernate schema validation passed, demo accounts created.
* Login → station list (14) → train search (2 trains NDLS→JP) → booking → HOLD → demo order → signature verification → booking `CONFIRMED` with seat assignment.
* Signed QR ticket generation, base64 PNG (360×360) and authenticity verification.
* Journey companion, itemised refund quote, cancellation with demo refund.
* Alternative journey search and admin statistics.
* RBAC check: a `ROLE_USER` token receives 403 on `/api/admin/**`.
* Bug found and fixed during testing: the original exclusion constraint omitted `journey_date`, which blocked reuse of a seat on different dates; corrected by Flyway `V3__fix_seat_overlap_scope.sql`.
* Added a feeder train via `V4__add_connecting_demo_train.sql` and adjusted its transfer time in `V5__increase_feeder_connection_buffer.sql` so the alternative-journey planner (NDLS → AGC → JP) satisfies the configured 45-minute connection buffer.

*Note:* the Docker daemon was unavailable in the verification environment, so `docker compose config` was validated but containers were not started. PostgreSQL 17 was run locally instead for all backend verification.

## Honest limitations

* The Testcontainers concurrency test is skipped here because the Docker daemon is not running in this environment; its logic is implemented and compiles.
* Real Razorpay and FCM delivery require credentials; in this environment they run in labelled demo/disabled mode.
* `flutter analyze` still reports style-level infos; no compile errors remain.
