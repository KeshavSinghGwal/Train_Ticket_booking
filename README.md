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
* PostgreSQL: localhost:5432 (persistent volume `postgres_data`)

The backend runs Flyway migrations on startup and seeds demonstration stations, trains, coaches, seats, fares and demo users.

### Option B — local Java + PostgreSQL

```bash
# create an empty database named bookbyown first
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/bookbyown
export SPRING_DATASOURCE_USERNAME=bookbyown
export SPRING_DATASOURCE_PASSWORD=your_password
export JWT_SECRET='a-long-random-secret-at-least-32-characters'
./mvnw -pl backend spring-boot:run
```

Windows PowerShell:

```powershell
$env:SPRING_DATASOURCE_URL='jdbc:postgresql://localhost:5432/bookbyown'
$env:SPRING_DATASOURCE_USERNAME='bookbyown'
$env:SPRING_DATASOURCE_PASSWORD='your_password'
$env:JWT_SECRET='a-long-random-secret-at-least-32-characters'
.\mvnw.cmd -pl backend spring-boot:run
```

### Flutter app

```bash
cd mobile
flutter pub get
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080   # Android emulator
# real device: use your machine's LAN IP, e.g. http://192.168.1.10:8080
# iOS simulator / desktop: http://localhost:8080
```

`API_BASE_URL` defaults to `http://10.0.2.2:8080` (Android emulator → host).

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
│   └── lib/
│       ├── core/            constants, theme, network, storage, payment, notifications, routing
│       ├── data/            models.dart, repositories/
│       ├── domain/providers/ auth, search, booking draft, tickets
│       └── presentation/    screens/ (23 screens), widgets/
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
./mvnw -pl backend test        # 38 unit tests; Testcontainers integration test skipped without Docker
cd mobile && flutter test      # widget smoke test
```

Detailed results: [`docs/TEST_REPORT.md`](docs/TEST_REPORT.md).

---

## 9. Important limitations

* FCM requires `google-services.json` / `GoogleService-Info.plist` and a service account; without them the app still runs and notifications are persisted in-app.
* Razorpay checkout uses the official Flutter plugin; with no keys the app uses a labelled simulation. Webhooks require a public HTTPS URL and configured `RAZORPAY_WEBHOOK_SECRET`.
* The rate limiter is in-process; use Redis for multi-instance deployments.
* No real railway data, no IRCTC integration, no live train running positions.
