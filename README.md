# HAZEM ROYAL

Native Android (Kotlin + Jetpack Compose) university meal reservation automation app communicating directly with the official Algerian PROGRES and ONOU APIs.

## Features
- **Direct PROGRES & ONOU Authentication:** Authenticates directly from the device with silent 401 session recovery and Android Keystore AES-256-GCM credential encryption.
- **Rolling 3-Day Meal Engine:** Checks confirmed server reservations, submits missing breakfast/lunch/dinner slots in the `Africa/Algiers` 3-day window (with optional Saturday exclusion), and re-queries the server to verify every booking.
- **Background Auto-Renewal:** Periodic 12-hour WorkManager sync (`HazemtaklWorker`) with network constraints, exponential backoff, and local notifications.
- **Biometric Gate & Localization:** Optional `BiometricPrompt` lock and Arabic (RTL) / English (LTR) language switching.
- **Confirmed History & Settings:** Offline-first Room cache (`hazemtakl.db`) for reservations, scheduler state, activity logs, and manual `wilayaCode` / `depotId` configuration.
