# Book By Own

**Advanced railway ticket booking application — portfolio / demonstration project.**

Book By Own is a full-stack mobile application: a Flutter (Material 3) client connected to a Java 17 / Spring Boot 3.5 backend with PostgreSQL, Flyway migrations, JWT security, OTP verification, Razorpay TEST-mode payments, Firebase Cloud Messaging, signed QR tickets, smart seat allocation, waitlist promotion and disruption recovery.

> ⚠️ **Demonstration only.** All trains, schedules, fares, PNRs, coach positions and QR tickets are simulated. This project does **not** access IRCTC or any real railway reservation system and its tickets are **not valid for travel**. The train-data layer is isolated (`com.bookbyown.backend.integration` / `TrainService`) so an authorised provider could be added later.

---

## 1. Technology stack

| Layer | Technologies |
|---|---|
| Mobile | Flutter 3.44+, Dart 3.12+, Material 3, Riverpod 2, Dio 5, GoRouter 14, flutter_secure_storage, Firebase Core + Messaging, razorpay_flutter |
| Backend | Java 17+, Spring Boot 3.5, Spring Web, Spring Security, JWT (jjwt), Spring Data JPA / Hibernate, Bean Validation, Flyway, Firebase Admin SDK, Razorpay Java SDK, ZXing QR, springdoc-openapi (Swagger) |
| Database | PostgreSQL 17 (btree_gist for exclusion constraint) |
| DevOps | Docker, Docker Compose, Maven Wrapper, Git |
| Tests | JUnit 5, Mockito, Spring Boot Test, Testcontainers, `flutter test` |

---

## 2. Quick start

### Option A — Docker Compose (recommended)

```bash
git clone <your-repo-url> && cd bookbyown
cp .env.example .env          # then edit secrets (at minimum JWT_SECRET)
docker compose up --build
```

* Backend: http://localhost:8080
* Swagger UI: http://localhost:8080/swagger-ui.html
* Health: http://localhost:8080/actuator/health
* PostgreSQL: localhost:5434 (persistent volume `postgres_data`; configurable
  with `POSTGRES_HOST_PORT`, defaults away from an existing local PostgreSQL on 5432)

The backend runs Flyway migrations on startup and seeds demonstration stations, trains, coaches, seats, fares and demo users.

### Option B — local Java + PostgreSQL (works from a terminal)

If Docker Desktop is not running, start the backend with one command:

```powershell
.\mvnw.cmd spring-boot:run
```

Run it from the repository root or from the `backend` folder; both work (the
`backend` folder contains a thin `mvnw.cmd` wrapper that delegates to the root
one). `.mvn/maven.config` points the Maven wrapper at the `backend` module, so
`-pl backend` is not required. On Windows a Maven profile bound to the
`validate` phase automatically creates (first run only) and starts an
**isolated** PostgreSQL cluster in `.local/pgdata` on port **5433** using the
PostgreSQL 17 binaries already installed on the machine, then launches the
backend on port 8080. The existing PostgreSQL service on port 5432 is left
untouched and you never have to call a helper script yourself.

Requirements: JDK 17+ and PostgreSQL 17 installed (binaries on `PATH` or
under `C:\Program Files\PostgreSQL`).

On macOS/Linux the automatic database profile does not apply. Start
PostgreSQL yourself and provide the connection settings before running
`./mvnw spring-boot:run`:

```bash
export SPRING_DATASOURCE_URL='jdbc:postgresql://127.0.0.1:5432/bookbyown'
export SPRING_DATASOURCE_USERNAME='bookbyown'
export SPRING_DATASOURCE_PASSWORD='change_me'
export JWT_SECRET='a-long-random-secret-at-least-32-characters'
./mvnw spring-boot:run
```

The optional helper scripts are still available for maintenance:
`.\scripts\dev-db.cmd -Action start|stop|status|reset` starts, stops, reports
or wipes the local cluster.

### Flutter app

The Flutter web runner is checked in, so the client runs from a terminal with
Chrome even when no Android/iOS emulator exists:

```powershell
cd mobile
flutter pub get
flutter run -d chrome
```

`flutter run -d chrome` picks a free local port and launches Chrome. The app
automatically calls the backend at `http://localhost:8080` on web/desktop
(CORS allows local origins by default), so no `--dart-define` is needed.

Optional: pin the port to 3000 and use another device:

```bash
flutter run -d chrome --web-port=3000
flutter run -d edge
# Android emulator: flutter run -d emulator-5554
# real device:      flutter run --dart-define=API_BASE_URL=http://192.168.1.10:8080
```

On an Android emulator the app automatically uses `10.0.2.2:8080`; pass
`--dart-define=API_BASE_URL=...` to target a physical device on the LAN.

---

## 3. Demo credentials

| Role | Email | Password |
|---|---|---|
| Customer | `user@bookbyown.com` | `User@1234` |
| Administrator | `admin@bookbyown.com` | `Admin@123` |

Passwords are BCrypt hashes in the database; the seed accounts are created by `DataInitializer` after Flyway runs. Both are pre-filled on the login screen.

During registration / password reset, OTPs are printed to the backend console and returned in the API response as `devOtp` because `app.demo-mode=true`. **Set `DEMO_MODE=false` and wire an SMS/email provider for any non-demo deployment.**

---

## 4. End-to-end demo flow

1. Login with the demo customer account.
2. Home → **Search trains** (e.g. `NDLS → JP`, tomorrow, `3A`).
3. Open a train → view stops and classes → **Select seat** (choose window/aisle and adjacent seats).
4. Enter passenger details → **Hold seats and continue to payment**.
5. Payment screen creates a backend order. With no Razorpay keys configured the app runs in clearly-labelled **demo payment** mode: tap **Pay** → simulated checkout → backend verifies the signature and confirms the booking.
6. Booking confirmation → **View QR ticket** → **Save ticket offline**.
7. My bookings → Journey Companion, PNR enquiry, cancellation & refund, waitlist status, notifications.
8. Admin login → Admin dashboard → statistics, bookings, disruption reporting.

A failed payment releases the seat hold immediately; you can also click **Simulate payment failure** on the payment screen.

---

## 5. Feature map

| Requirement | Implementation |
|---|---|
| Auth | `AuthController`, `AuthService`, `OtpService`, JWT access/refresh tokens, refresh rotation + revocation, BCrypt, OTP hash/expiry/retry limits, rate-limited endpoints, lockout after 5 failures |
| Search | `TrainService.search` with sorting (departure/arrival/duration/price), pagination, per-class availability and itemised fare |
| Seat allocation | `SeatAllocationService` — window/aisle preference, adjacent group allocation, segment-level occupancy, optimistic UI + pessimistic DB locking |
| Booking | atomic hold → PNR generation → payment → confirmation; `BookingStateMachine` for status transitions |
| Payments | `PaymentService`, `RazorpayGateway`, HMAC verification, idempotency keys, webhook event dedup, refunds |
| QR wallet | `QrTicketService` (signed JWT payload + ZXing PNG), offline storage in Flutter SharedPreferences, online verification endpoint |
| Waitlist | FIFO queue, automatic promotion after cancellation/hold expiry, FCM notification |
| Alternatives | `AlternativeJourneyService` — bounded DFS with configurable minimum connection buffer |
| Disruption | `DisruptionService` — mark delayed/cancelled, notify affected bookings, attach alternatives |
| FCM | `NotificationService` + `FirebaseConfig` + Flutter `FcmService`, multiple device tokens per user |
| Admin | `AdminController` under `/api/admin/**` (ROLE_ADMIN only), stats, CRUD, rules, disruption reporting |
| Preferences | `PreferencesService`, saved routes, favourite class/seat/station, frequent passengers |
| Docs | Swagger UI, `docs/` architecture, ER diagram, API flows |

---

## 6. Project structure

```
bookbyowm/
├── backend/
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/
│       ├── main/java/com/bookbyown/backend/
│       │   ├── controller/ service/ repository/ entity/ dto/
│       │   ├── security/ config/ exception/ validation/
│       │   ├── integration/ scheduler/ util/
│       │   └── BackendApplication.java
│       └── main/resources/
│           ├── application.yml
│           └── db/migration/V1__init.sql, V2__seed_demo_data.sql, V3__fix_seat_overlap_scope.sql
├── mobile/
│   ├── pubspec.yaml
│   ├── web/                 Flutter web runner (terminal-friendly frontend)
│   └── lib/
│       ├── core/            constants, theme, network, storage, payment, notifications, routing
│       ├── data/            models.dart, repositories/
│       ├── domain/providers/ auth, search, booking draft, tickets
│       └── presentation/    screens/ (23 screens), widgets/
├── scripts/                 dev-db, run-backend and run-frontend helpers
├── docs/                    ARCHITECTURE.md, ER_DIAGRAM.md, API_FLOWS.md, FIREBASE_SETUP.md, RAZORPAY_SETUP.md, TEST_REPORT.md
├── docker-compose.yml
├── .env.example
└── pom.xml                  (Maven parent + wrapper)
```

---

## 7. Environment variables

See `.env.example`. Important ones:

* `JWT_SECRET` — ≥ 32 characters; never commit the real value.
* `SPRING_DATASOURCE_*` — database connection.
* `RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET` / `RAZORPAY_WEBHOOK_SECRET` — TEST-mode keys; the secret **never** goes into Flutter.
* `FIREBASE_ENABLED` + `FIREBASE_CREDENTIALS_FILE` — path to a service-account JSON mounted into the container.
* `DEMO_MODE=true` — exposes `devOtp` and simulated payments. Disable in production-like environments.
* `SEAT_HOLD_MINUTES`, `OTP_EXPIRY_MINUTES`, `OTP_MAX_ATTEMPTS`, `MIN_CONNECTION_BUFFER_MINUTES`.

---

## 8. Testing

```bash
./mvnw test                   # 38 unit tests; Testcontainers integration test skipped without Docker
cd mobile && flutter test      # widget smoke test
```

Detailed results: [`docs/TEST_REPORT.md`](docs/TEST_REPORT.md).

---

## 9. Important limitations

* FCM requires `google-services.json` / `GoogleService-Info.plist` and a service account; without them the app still runs and notifications are persisted in-app.
* Razorpay checkout uses the official Flutter plugin; with no keys the app uses a labelled simulation. Webhooks require a public HTTPS URL and configured `RAZORPAY_WEBHOOK_SECRET`.
* The rate limiter is in-process; use Redis for multi-instance deployments.
* No real railway data, no IRCTC integration, no live train running positions.
