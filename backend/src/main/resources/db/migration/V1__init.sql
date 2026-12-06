-- Book By Own - initial schema (demonstration system, not connected to any railway)
-- Flyway V1: core tables, constraints and indexes.

CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ------------------------------------------------------------------ identity
CREATE TABLE roles (
    id   BIGSERIAL PRIMARY KEY,
    name VARCHAR(40) NOT NULL UNIQUE
);

CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(160) UNIQUE,
    mobile        VARCHAR(20) UNIQUE,
    full_name     VARCHAR(120) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    enabled       BOOLEAN NOT NULL DEFAULT TRUE,
    verified      BOOLEAN NOT NULL DEFAULT FALSE,
    account_locked_until TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT users_contact_check CHECK (email IS NOT NULL OR mobile IS NOT NULL)
);

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles(id),
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE refresh_tokens (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    jti_hash    VARCHAR(64) NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked     BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_refresh_user ON refresh_tokens(user_id);

CREATE TABLE revoked_tokens (
    id         BIGSERIAL PRIMARY KEY,
    jti_hash   VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE otp_codes (
    id          BIGSERIAL PRIMARY KEY,
    destination VARCHAR(160) NOT NULL,
    purpose     VARCHAR(30) NOT NULL,
    code_hash   VARCHAR(100) NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    attempts    INTEGER NOT NULL DEFAULT 0,
    consumed    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_otp_destination ON otp_codes(destination, purpose, created_at DESC);

CREATE TABLE login_attempts (
    id           BIGSERIAL PRIMARY KEY,
    identity_key VARCHAR(160) NOT NULL,
    successful   BOOLEAN NOT NULL DEFAULT FALSE,
    attempted_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_login_attempts ON login_attempts(identity_key, attempted_at DESC);

CREATE TABLE device_tokens (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token      VARCHAR(512) NOT NULL,
    platform   VARCHAR(20) NOT NULL DEFAULT 'ANDROID',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, token)
);
CREATE INDEX idx_device_token ON device_tokens(token);

-- ------------------------------------------------------------------ railway
CREATE TABLE stations (
    id     BIGSERIAL PRIMARY KEY,
    code   VARCHAR(10) NOT NULL UNIQUE,
    name   VARCHAR(120) NOT NULL,
    city   VARCHAR(120) NOT NULL,
    state  VARCHAR(120)
);

CREATE TABLE trains (
    id        BIGSERIAL PRIMARY KEY,
    number    VARCHAR(20) NOT NULL UNIQUE,
    name      VARCHAR(120) NOT NULL,
    train_type VARCHAR(40) NOT NULL DEFAULT 'EXPRESS',
    active    BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE train_stops (
    id             BIGSERIAL PRIMARY KEY,
    train_id       BIGINT NOT NULL REFERENCES trains(id) ON DELETE CASCADE,
    station_id     BIGINT NOT NULL REFERENCES stations(id),
    stop_number    INTEGER NOT NULL,
    arrival_time   TIME,
    departure_time TIME NOT NULL,
    distance_km    INTEGER NOT NULL DEFAULT 0,
    halt_minutes   INTEGER NOT NULL DEFAULT 0,
    UNIQUE (train_id, stop_number),
    UNIQUE (train_id, station_id)
);
CREATE INDEX idx_stops_station ON train_stops(station_id);

CREATE TABLE train_schedules (
    id           BIGSERIAL PRIMARY KEY,
    train_id     BIGINT NOT NULL REFERENCES trains(id) ON DELETE CASCADE,
    journey_date DATE NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'ON_TIME',
    delay_minutes INTEGER NOT NULL DEFAULT 0,
    UNIQUE (train_id, journey_date)
);
CREATE INDEX idx_schedule_date ON train_schedules(journey_date);

CREATE TABLE coaches (
    id           BIGSERIAL PRIMARY KEY,
    train_id     BIGINT NOT NULL REFERENCES trains(id) ON DELETE CASCADE,
    class_code   VARCHAR(10) NOT NULL,
    coach_number VARCHAR(20) NOT NULL,
    seat_rows    INTEGER NOT NULL DEFAULT 6,
    seats_per_row INTEGER NOT NULL DEFAULT 4,
    position_note VARCHAR(160),
    UNIQUE (train_id, coach_number)
);

CREATE TABLE seats (
    id          BIGSERIAL PRIMARY KEY,
    coach_id    BIGINT NOT NULL REFERENCES coaches(id) ON DELETE CASCADE,
    seat_number VARCHAR(10) NOT NULL,
    seat_type   VARCHAR(12) NOT NULL DEFAULT 'AISLE',
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (coach_id, seat_number)
);

-- segment-level occupancy: one physical seat may be sold again on a
-- non-overlapping [boarding_stop_no, deboarding_stop_no) journey portion
CREATE TABLE seat_reservations (
    id                BIGSERIAL PRIMARY KEY,
    seat_id           BIGINT NOT NULL REFERENCES seats(id) ON DELETE CASCADE,
    booking_id        BIGINT,
    journey_date      DATE NOT NULL,
    boarding_stop_no  INTEGER NOT NULL,
    deboarding_stop_no INTEGER NOT NULL,
    boarding_station_id BIGINT NOT NULL REFERENCES stations(id),
    deboarding_station_id BIGINT NOT NULL REFERENCES stations(id),
    status            VARCHAR(16) NOT NULL DEFAULT 'HOLD',
    hold_reference    VARCHAR(64),
    expires_at        TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT reservation_segment_check CHECK (deboarding_stop_no > boarding_stop_no)
);
CREATE INDEX idx_reservations_seat_date ON seat_reservations(seat_id, journey_date);
CREATE INDEX idx_reservations_booking ON seat_reservations(booking_id);
CREATE INDEX idx_reservations_hold ON seat_reservations(hold_reference, status);
-- Database-level guarantee against double booking of a confirmed seat on
-- overlapping segments. HOLD rows are excluded; they are re-validated under
-- a pessimistic lock at confirmation time.
ALTER TABLE seat_reservations
    ADD CONSTRAINT seat_no_overlap EXCLUDE USING gist (
        seat_id WITH =,
        int4range(boarding_stop_no, deboarding_stop_no, '[)') WITH &&
    ) WHERE (status = 'CONFIRMED');

-- ------------------------------------------------------------------ booking
CREATE TABLE bookings (
    id                BIGSERIAL PRIMARY KEY,
    pnr               VARCHAR(12) NOT NULL UNIQUE,
    user_id           BIGINT NOT NULL REFERENCES users(id),
    train_id          BIGINT NOT NULL REFERENCES trains(id),
    schedule_id       BIGINT REFERENCES train_schedules(id),
    journey_date      DATE NOT NULL,
    from_station_id   BIGINT NOT NULL REFERENCES stations(id),
    to_station_id     BIGINT NOT NULL REFERENCES stations(id),
    travel_class      VARCHAR(10) NOT NULL,
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    base_amount       NUMERIC(10,2) NOT NULL DEFAULT 0,
    tax_amount        NUMERIC(10,2) NOT NULL DEFAULT 0,
    fee_amount        NUMERIC(10,2) NOT NULL DEFAULT 0,
    total_amount      NUMERIC(10,2) NOT NULL DEFAULT 0,
    idempotency_key   VARCHAR(100) UNIQUE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    confirmed_at      TIMESTAMPTZ,
    cancelled_at      TIMESTAMPTZ
);
CREATE INDEX idx_bookings_user ON bookings(user_id, created_at DESC);
CREATE INDEX idx_bookings_pnr ON bookings(pnr);
CREATE INDEX idx_bookings_train_date ON bookings(train_id, journey_date);

CREATE TABLE booking_passengers (
    id              BIGSERIAL PRIMARY KEY,
    booking_id      BIGINT NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    name            VARCHAR(120) NOT NULL,
    age             INTEGER NOT NULL,
    gender          VARCHAR(10) NOT NULL,
    seat_preference VARCHAR(20),
    seat_id         BIGINT REFERENCES seats(id),
    seat_number     VARCHAR(10),
    coach_number    VARCHAR(20),
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING'
);
CREATE INDEX idx_passengers_booking ON booking_passengers(booking_id);

-- ------------------------------------------------------------------ money
CREATE TABLE payments (
    id                  BIGSERIAL PRIMARY KEY,
    booking_id          BIGINT NOT NULL REFERENCES bookings(id),
    razorpay_order_id   VARCHAR(80) UNIQUE,
    razorpay_payment_id VARCHAR(80),
    signature           VARCHAR(160),
    amount              NUMERIC(10,2) NOT NULL,
    currency            VARCHAR(10) NOT NULL DEFAULT 'INR',
    status              VARCHAR(20) NOT NULL DEFAULT 'CREATED',
    idempotency_key     VARCHAR(100) NOT NULL UNIQUE,
    failure_reason      VARCHAR(255),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_payments_booking ON payments(booking_id);

CREATE TABLE payment_events (
    id           BIGSERIAL PRIMARY KEY,
    payment_id   BIGINT REFERENCES payments(id),
    event_id     VARCHAR(120) NOT NULL,
    event_type   VARCHAR(60) NOT NULL,
    payload      JSONB,
    signature_ok BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (event_id, event_type)
);

CREATE TABLE refunds (
    id                 BIGSERIAL PRIMARY KEY,
    payment_id         BIGINT NOT NULL REFERENCES payments(id),
    booking_id         BIGINT NOT NULL REFERENCES bookings(id),
    amount             NUMERIC(10,2) NOT NULL,
    status             VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    razorpay_refund_id VARCHAR(80),
    reason             VARCHAR(255),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    processed_at       TIMESTAMPTZ
);
CREATE INDEX idx_refunds_booking ON refunds(booking_id);

CREATE TABLE fare_rules (
    id               BIGSERIAL PRIMARY KEY,
    train_id         BIGINT REFERENCES trains(id) ON DELETE CASCADE,
    class_code       VARCHAR(10) NOT NULL,
    base_fare_per_km NUMERIC(10,2) NOT NULL,
    tax_percent      NUMERIC(6,2) NOT NULL DEFAULT 5,
    service_fee      NUMERIC(10,2) NOT NULL DEFAULT 20,
    UNIQUE (train_id, class_code)
);

CREATE TABLE cancellation_rules (
    id                       BIGSERIAL PRIMARY KEY,
    hours_before_departure   INTEGER NOT NULL,
    refund_percent           NUMERIC(6,2) NOT NULL,
    flat_fee                 NUMERIC(10,2) NOT NULL DEFAULT 0,
    UNIQUE (hours_before_departure)
);

-- ------------------------------------------------------------------ waitlist
CREATE TABLE waitlist_entries (
    id              BIGSERIAL PRIMARY KEY,
    booking_id      BIGINT NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    user_id         BIGINT NOT NULL REFERENCES users(id),
    train_id        BIGINT NOT NULL REFERENCES trains(id),
    journey_date    DATE NOT NULL,
    from_stop_no    INTEGER NOT NULL,
    to_stop_no      INTEGER NOT NULL,
    class_code      VARCHAR(10) NOT NULL,
    seat_preference VARCHAR(20),
    queue_position  INTEGER NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    promoted_at     TIMESTAMPTZ
);
CREATE INDEX idx_waitlist_route ON waitlist_entries(train_id, journey_date, class_code, status, queue_position);

-- ------------------------------------------------------------------ messaging
CREATE TABLE notifications (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title      VARCHAR(180) NOT NULL,
    body       VARCHAR(600) NOT NULL,
    type       VARCHAR(60) NOT NULL,
    data       JSONB,
    is_read    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_user ON notifications(user_id, created_at DESC);

CREATE TABLE service_disruptions (
    id            BIGSERIAL PRIMARY KEY,
    train_id      BIGINT NOT NULL REFERENCES trains(id),
    journey_date  DATE NOT NULL,
    disruption_type VARCHAR(20) NOT NULL,
    delay_minutes INTEGER NOT NULL DEFAULT 0,
    reason        VARCHAR(500),
    reported_by   BIGINT REFERENCES users(id),
    resolved_at   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_disruptions_train_date ON service_disruptions(train_id, journey_date);

-- ------------------------------------------------------------------ preferences
CREATE TABLE saved_journeys (
    id               BIGSERIAL PRIMARY KEY,
    user_id          BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    from_station_id  BIGINT NOT NULL REFERENCES stations(id),
    to_station_id    BIGINT NOT NULL REFERENCES stations(id),
    class_code       VARCHAR(10),
    seat_preference  VARCHAR(20),
    is_favourite     BOOLEAN NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, from_station_id, to_station_id)
);

CREATE TABLE user_preferences (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    preferred_class     VARCHAR(10),
    seat_preference     VARCHAR(20),
    favourite_station_id BIGINT REFERENCES stations(id),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE frequent_passengers (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name            VARCHAR(120) NOT NULL,
    age             INTEGER NOT NULL,
    gender          VARCHAR(10) NOT NULL,
    seat_preference VARCHAR(20),
    UNIQUE (user_id, name, age)
);
