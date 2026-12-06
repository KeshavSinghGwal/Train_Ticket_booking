# Database ER diagram

Generated conceptually from `backend/src/main/resources/db/migration/V1__init.sql` (+ `V3__fix_seat_overlap_scope.sql`).

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : assigned
    USERS ||--o{ REFRESH_TOKENS : owns
    USERS ||--o{ DEVICE_TOKENS : registers
    USERS ||--o{ NOTIFICATIONS : receives
    USERS ||--o{ BOOKINGS : makes
    USERS ||--o{ SAVED_JOURNEYS : saves
    USERS ||--o{ USER_PREFERENCES : configures
    USERS ||--o{ FREQUENT_PASSENGERS : stores
    USERS ||--o{ WAITLIST_ENTRIES : joins

    STATIONS ||--o{ TRAIN_STOPS : served_by
    TRAINS ||--o{ TRAIN_STOPS : has
    TRAINS ||--o{ TRAIN_SCHEDULES : scheduled
    TRAINS ||--o{ COACHES : composed_of
    COACHES ||--o{ SEATS : contains
    SEATS ||--o{ SEAT_RESERVATIONS : occupied_by

    BOOKINGS ||--o{ BOOKING_PASSENGERS : includes
    BOOKINGS ||--o{ SEAT_RESERVATIONS : reserves
    BOOKINGS ||--o{ PAYMENTS : paid_by
    BOOKINGS ||--o{ REFUNDS : refunded
    BOOKINGS ||--o{ WAITLIST_ENTRIES : waitlisted
    PAYMENTS ||--o{ PAYMENT_EVENTS : webhook_events
    PAYMENTS ||--o{ REFUNDS : reversed_by

    TRAINS ||--o{ SERVICE_DISRUPTIONS : disrupted
    TRAINS ||--o{ FARE_RULES : priced_by
```

## Key tables and constraints

| Table | Purpose / constraints |
|---|---|
| `users`, `roles`, `user_roles` | identity, BCrypt hashes, RBAC; unique email/mobile |
| `refresh_tokens`, `revoked_tokens` | hashed JTI, expiry, logout invalidation |
| `otp_codes`, `login_attempts` | hashed OTP, expiry/attempts, rate-limit evidence |
| `stations`, `trains`, `train_stops` | network and ordered stop sequence; unique `(train_id, stop_number)` |
| `train_schedules` | per-date status/delay; unique `(train_id, journey_date)` |
| `coaches`, `seats` | physical inventory; unique coach number and seat number per coach |
| `seat_reservations` | **segment-level** occupancy with `(seat_id, journey_date, int4range(...))` exclusion constraint for CONFIRMED rows |
| `bookings`, `booking_passengers` | PNR unique, status, itemised fare, passenger details |
| `payments`, `payment_events`, `refunds` | idempotency key, Razorpay IDs, webhook dedup, refund state |
| `waitlist_entries` | FIFO `queue_position`, status, promotion time |
| `notifications`, `device_tokens` | persistent notification log + multiple devices per user |
| `service_disruptions` | admin-reported delay/cancellation history |
| `saved_journeys`, `user_preferences`, `frequent_passengers` | personalisation data |
| `fare_rules`, `cancellation_rules` | backend-owned pricing and refund policy |

Indexes exist on all high-traffic foreign keys, `(user_id, created_at)`, `(seat_id, journey_date)`, `(train_id, journey_date, class_code, status, queue_position)` and OTP/login lookup columns.
