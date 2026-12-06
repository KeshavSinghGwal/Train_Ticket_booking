# Firebase Cloud Messaging setup

FCM is optional for the local demo: with `FIREBASE_ENABLED=false` (default) notifications are still persisted in the backend and visible in the app's Notifications screen; the backend logs `[FCM DISABLED]`.

## Backend (Firebase Admin SDK)

1. Create a Firebase project in the Firebase console.
2. Project settings → Service accounts → **Generate new private key** → save as `firebase-service-account.json` in the repository root (it is git-ignored).
3. Set in `.env`:
   ```dotenv
   FIREBASE_ENABLED=true
   FIREBASE_CREDENTIALS_FILE=/app/firebase-service-account.json
   ```
   `docker-compose.yml` mounts `./firebase-service-account.json` at that path.
4. Restart the backend. `FirebaseConfig` initialises `FirebaseApp` only when `app.firebase-enabled=true`.

## Flutter client

1. Android: download `google-services.json` into `mobile/android/app/`.
2. iOS: download `GoogleService-Info.plist` into `mobile/ios/Runner/` and open the project in Xcode once to register the file.
3. `main.dart` calls `Firebase.initializeApp()` inside a `try/catch`; if native config is missing the app continues in demo mode.
4. `FcmService.initialize()` requests notification permission, obtains the device token and registers foreground callbacks.
5. On profile load, `FcmService.registerWithBackend` sends the token to `POST /api/auth/devices`. Multiple devices per account are supported via `device_tokens(user_id, token)`.

## Notification events

`BOOKING_CONFIRMED`, `PAYMENT_CONFIRMED`, `PAYMENT_FAILED`, `BOOKING_CANCELLED`, `REFUND_STATUS`, `WAITLIST_UPDATE`, `TRAIN_DELAY`, `TRAIN_CANCELLATION`, `JOURNEY_REMINDER`.

Firebase is a delivery channel only — authentication remains JWT + BCrypt + OTP on the backend.
