# HAZEM ROYAL (`hazemtakl`) — AI Studio Context & Architecture Bundle

> **Purpose:** Complete technical reference for rebuilding **HAZEM ROYAL** as a native **Android (Kotlin + Jetpack Compose)** application based on the existing Flutter codebase (`C:\Users\Admin\.gemini\antigravity\scratch\hazemtakl`).
> **Security Note:** No user passwords, session tokens, private certificates, keystores, or personal account data are included. Any endpoint or behavior not present in the inspected source code is explicitly marked `NOT DOCUMENTED` or `UNKNOWN`.

---

## 1. Complete Application Architecture

The Flutter application follows a clean, offline-first layered architecture:

- **Presentation Layer (`lib/features/*/screens/` + `lib/core/theme/` + `lib/core/widgets/`):**
  - Reactive UI driven by **Riverpod** (`AsyncNotifier`, `Notifier`, `ProviderScope`).
  - Centralized Persona 5 Royal-inspired dark theme (`HazemRoyalTheme`), custom reusable components (`RoyalLayeredCard`, `RoyalSectionHeader`, `RoyalDiagonalDivider`, `RoyalActionButton`, `HazemRoyalBrandBanner`, `RoyalStatePanel`), and Arabic-first RTL layout.
- **Domain / Service Layer (`lib/data/services/progres_service.dart` + `lib/data/repositories/reservation_repository.dart`):**
  - `ReservationRepository` mediates between UI/Workers and `ProgresService`, `AppDatabase`, and `SecureStorageService`.
  - `ProgresService` orchestrates authentication, silent 401 session recovery, rolling 3-day window calculation, meal booking, and server-state verification.
- **Data & Network Layer (`lib/data/datasources/progres_api_datasource.dart` + `lib/core/network/`):**
  - Direct device-to-platform HTTP communication with official Algerian higher-education APIs (`progres.mesrs.dz` and `gs-api.onou.dz`)—zero intermediary server.
  - `DioClient` provides exponential backoff + jitter retries for transient errors (`429`, `5xx`, timeouts, DNS/socket errors).
- **Persistence & Security Layer (`lib/core/database/app_database.dart` + `lib/core/security/`):**
  - `AppDatabase` (`sqflite`, `hazemtakl.db`) stores cached reservations, scheduler settings, and redacted activity logs.
  - `SecureStorageService` (`flutter_secure_storage`, Android Keystore / EncryptedSharedPreferences) stores matricule, password, JWT/ONOU tokens, UUID, establishment ID, and token expiration.
- **Background & Notifications (`lib/background/` + `lib/core/scheduler/` + `lib/core/notifications/`):**
  - `SchedulerService` registers a 12-hour periodic `WorkManager` task (`hazemtakl_periodic_sync`) requiring `NetworkType.connected`.
  - `HazemtaklWorker` runs `checkAndBook3Days(isAutomatic: true)` with a 5-minute lock and dispatches Android local notifications.

### Suggested Kotlin + Jetpack Compose Mapping
| Flutter Component | Recommended Kotlin / Jetpack Compose Equivalent |
|---|---|
| `flutter_riverpod` | Hilt DI + `ViewModel` + `StateFlow` / `collectAsStateWithLifecycle()` |
| `dio` + `DioClient.executeWithRetry` | OkHttp3 + Retrofit2 + Kotlin Coroutines retry/backoff interceptor |
| `sqflite` (`AppDatabase`) | Room (`@Database`, `@Entity`, `@Dao`, `@Transaction`) |
| `flutter_secure_storage` | `EncryptedSharedPreferences` / Android Keystore (`security-crypto`) |
| `workmanager` | AndroidX `WorkManager` (`CoroutineWorker`, `PeriodicWorkRequestBuilder`) |
| `flutter_local_notifications` | `NotificationManagerCompat` + `NotificationCompat.Builder` |
| `local_auth` | `androidx.biometric.BiometricPrompt` |
| `connectivity_plus` | `ConnectivityManager` + `NetworkCapabilities.NET_CAPABILITY_INTERNET` |

---

## 2. Existing Screens & Functionality

1. **Root & Biometric Gate (`lib/app.dart` — `HazemtaklApp`, `_BiometricGate`):**
   - Watches `localeProvider` (`ar` / `en`) and `authProvider`.
   - If unauthenticated -> `LoginScreen`.
   - If authenticated -> `_BiometricGate` checks `biometricLockEnabledProvider`; if enabled, prompts `BiometricService.authenticate()` before revealing `DashboardScreen`.
2. **Login Screen (`lib/features/auth/screens/login_screen.dart` — `LoginScreen`):**
   - Displays `HazemRoyalBrandBanner`, PROGRES login title/subtitle, `matricule` numeric input, obscured `password` input with visibility toggle, error card (`AppException.localizedMessage`), `RoyalActionButton` (`دخول آمن`), and Android Keystore security notice.
3. **Home / Dashboard Screen (`lib/features/dashboard/screens/dashboard_screen.dart` — `DashboardScreen`):**
   - **AppBar:** Compact `HazemRoyalBrandBanner`, `HAZEM ROYAL` title, History icon button (`ReservationDetailScreen`), Settings icon button (`SettingsScreen`).
   - **Student & Restaurant Card:** Shows `studentName`, `establishmentName`, `depotId`, `wilayaCode`, and quick-tune button to `SettingsScreen`.
   - **Error Banner:** Displays `data.errorMessage` when present.
   - **Stats & Primary Booking CTA:** Shows `lastReservedDate` and `nextScheduledRunDate`, plus `RoyalActionButton` (`تشيك وحجز 3 أيام الآن`) triggering `checkAndBook3Days`.
   - **Auto-Reserve Toggle:** `SwitchListTile` for `autoReserveEnabled`; turning ON shows an `AlertDialog` consent prompt before enabling `WorkManager` periodic sync.
   - **Rolling 3-Day Window & Animated Date Selector:** Displays 3 selectable date pills from `DateUtilsDz.generateRolling3DayWindow`; tapping a date highlights it in `#E60023` with `#FFD76A` border and updates `_SelectedDayMealsCard` showing **Breakfast (`فطور الصباح`)**, **Lunch (`الغداء`)**, and **Dinner (`العشاء`)** confirmation states.
   - **Recent Activity Logs:** Up to 15 latest `ActivityLog` items with color-coded status strips.
   - **Pull-to-Refresh:** `RefreshIndicator` calls `syncFromServer`.
4. **Reservation History Screen (`lib/features/reservations/screens/reservation_detail_screen.dart` — `ReservationDetailScreen`):**
   - Lists cached `MealReservation` items (`dateReserve`, `mealNameAr`, `depotName`, `#serverId`) with refresh button (`syncFromServer`) and empty/error `RoyalStatePanel`.
5. **Settings Screen (`lib/features/settings/screens/settings_screen.dart` — `SettingsScreen`):**
   - Editable `wilayaCode` and numeric `depotId` saved via `updateSettings`.
   - `excludeSaturday` switch (`استثناء يوم السبت`).
   - `biometricLock` switch (`قفل البصمة`).
   - Language `SegmentedButton` (`العربية` / `English`).
   - Clear Data & Logout button (`FilledButton.icon`) with confirmation dialog (`logout(clearAll: true)`).

---

## 3. Authentication & Session Management

- **Primary Login (`ProgresApiDataSource.login`):**
  1. `POST https://progres.mesrs.dz/api/authentication/v1/` with `{"username": matricule, "password": password}`.
  2. Extracts `token` (PROGRES JWT), `uuid`, `expirationDate`, `etablissementId`, and optional `wilaya`.
  3. Exchanges PROGRES token for an ONOU dining token via `POST https://gs-api.onou.dz/api/loginpwebetu`.
  4. Saves encrypted `matricule`, `password`, `progresToken`, `onouToken`, `uuid`, `establishmentId`, and `expirationIso` in `SecureStorageService` (Android Keystore).
  5. Fetches student profile (`fetchStudentProfile`) and stores `studentName` + `establishmentName` in SQLite `scheduler_state`.
- **Token Expiration & Silent Recovery (`ProgresService.refreshSession`):**
  - `AuthSession.isExpired` checks `expirationDate` with a 2-minute buffer (`NOT DOCUMENTED` whether PROGRES has a refresh endpoint; code comments explicitly state *"PROGRES does not expose a JWT refresh endpoint"*).
  - On HTTP `401` (`AuthException`), `ProgresService` reads encrypted `matricule` + `password` from Android Keystore and re-runs `login()` silently to obtain fresh PROGRES + ONOU tokens.

---

## 4. Actual PROGRES & ONOU API Integration

### Base URLs & Headers (`lib/core/constants/api_constants.dart`)
- **PROGRES Base URL:** `https://progres.mesrs.dz/api`
  - `User-Agent`: `WebEtu/2.1.4 (Linux; Android 13; Build/TP1A.220624.014)`
  - `Authorization`: `<raw_progres_jwt>` (NO `Bearer ` prefix on PROGRES endpoints)
- **ONOU Dining Base URL:** `https://gs-api.onou.dz/api`
  - `User-Agent`: `okhttp/4.12.0`
  - `authorization`: `Bearer <onou_token>` (except `/loginpwebetu`, which sends raw `progresToken` in `authorization`)
  - **ONOU Request Signing Headers** (`_buildOnouHeaders`):
    - `X-Timestamp`: Unix epoch seconds (`DateTime.now().millisecondsSinceEpoch ~/ 1000`)
    - `X-Nonce`: UUID v4
    - `X-Signature`: `HMAC-SHA256(key = ApiConstants.onouSigningKey, message = "$ts|$nonce|$bodyStr")` lowercase hex. *(Note: `onouSigningKey` is a public client constant observed in Webetu; replace/configure appropriately in native build.)*

### Verified Endpoints
1. **PROGRES Auth:** `POST /authentication/v1/`
   - Body: `{"username": "<matricule>", "password": "<password>"}`
   - Response fields read: `token`, `uuid`, `expirationDate`, `etablissementId`, `wilaya`.
2. **ONOU Session Exchange:** `POST /loginpwebetu`
   - Body: `{"uuid": "<uuid>", "token": "<progresToken>", "wilaya": "<wilayaCode>", "residence": 0}`
   - Response fields read: `token` (falls back to `progresToken` if empty).
3. **Student Personal Info:** `GET /infos/bac/{uuid}/individu`
   - Response fields read: `prenomArabe`, `nomArabe`, `prenomLatin`, `nomLatin`.
4. **Student Academic / Establishment Info:** `GET /infos/bac/{uuid}/dias`
   - Response: JSON array; first object fields read: `etablissementId`, `llEtablissementArabe`, `llEtablissementLatin`, `anneeAcademiqueCode`.
5. **Existing Meal Reservations:** `GET /meal-reservations/student?token={onouToken}`
   - Response: `{"data": [ { "id": int, "date_reserve": "YYYY-MM-DD", "menu_type": int, "mealtype_ar": String, "mealtype_fr": String?, "depot_ar": String? } ]}`.
6. **Reserve Meal:** `POST /reservemeal`
   - Body:
     ```json
     {
       "uuid": "<uuid>",
       "wilaya": "<wilayaCode>",
       "residence": 0,
       "token": "<onouToken>",
       "details": [
         "{\"date_reserve\":\"YYYY-MM-DD\",\"menu_type\":1,\"idDepot\":51}"
       ]
     }
     ```
     *(Notice `details` is an array containing a JSON-encoded string!)*
   - Response: `{"data": [ { "status": bool, "message": String } ]}`. Accepted if `status == true` or `message.contains('بنجاح')`.
7. **Dynamic Restaurant / Depot Listing Endpoint:** `NOT DOCUMENTED` (no endpoint exists in the codebase; `wilayaCode` and `depotId` are configured manually).
8. **Meal Menu / Availability Endpoint:** `NOT DOCUMENTED` (the app assumes `MealType` 1, 2, 3 and verifies confirmation via `/meal-reservations/student`).

---

## 5. Restaurant, Date, and Meal Data Structures

- **`MealType` (`lib/data/models/meal_reservation.dart`):**
  - `breakfast(1, 'فطور الصباح', 'Breakfast')`
  - `lunch(2, 'الغداء', 'Lunch')`
  - `dinner(3, 'العشاء', 'Dinner')`
- **Restaurant Configuration:** Stored in `scheduler_state` (`wilaya_code` default `'05'`, `depot_id` default `51`, `establishment_name` from PROGRES `/dias`, `depot_ar` per reservation from ONOU).
- **Date Rules (`lib/core/utils/date_utils_dz.dart`):**
  - Anchored to `Africa/Algiers` (`UTC+1`).
  - `generateRolling3DayWindow`: returns 3 ISO dates (`YYYY-MM-DD`) starting from today (`[today, today+1, today+2]`), skipping Saturday (`weekday == 6`) and shifting forward if `excludeSaturday == true` (max 7-day lookahead).
  - `isDateEligible`: rejects past dates (before Algiers today) and Saturdays when `excludeSaturday == true`.

---

## 6. Exact Reservation Workflow & Confirmation Conditions

Implemented in `ProgresService.checkAndBook3Days({bool isAutomatic = false})`:
1. Verify internet connectivity (`NoInternetException` if offline).
2. Read `exclude_saturday`, `wilaya_code`, `depot_id` from SQLite `scheduler_state` and `onouToken`/`uuid` from `SecureStorage`.
3. **Fetch Server Truth:** Call `getExistingReservations()` (`GET /meal-reservations/student`).
4. **Compute Target Window:** `DateUtilsDz.generateRolling3DayWindow(...)`.
5. **Duplicate Prevention & Submission:** For each eligible `date` in `targetWindow` and each `meal` in `[breakfast, lunch, dinner]`:
   - Skip if already present in server `existing` list (`r.dateReserve == date && r.mealType == meal`).
   - Otherwise `POST /reservemeal` (on `AuthException`, call `refreshSession()` and retry once).
6. **Server-Side Confirmation (Critical):** Do NOT trust the `POST /reservemeal` response alone—re-query `getExistingReservations()` (`GET /meal-reservations/student`) and atomically replace SQLite `reservations` table (`replaceServerReservations`) with verified server records!
7. Compute `lastReservedDate`, `nextScheduledRunDate` (`runOnFinalDay = true` -> equals `lastReservedDate`), update `scheduler_state`, insert `ActivityLog`, and return `ReservationCheckResult`.

---

## 7. Booking History & Reservation Status Handling

- **`ReservationStatus`:** `confirmed`, `failed`, `ineligible`, `pending`. (Server-fetched items from `/meal-reservations/student` are always mapped to `ReservationStatus.confirmed`.)
- **`CheckOutcome` (`lib/data/models/reservation_check_result.dart`):**
  - `alreadyUpToDate`: `requestedCount == 0 && allFull`
  - `success`: `allFull` (all 3 meals confirmed for all 3 dates in window)
  - `partialSuccess`: `confirmedInWindow > 0` (some but not all confirmed)
  - `failure`: `confirmedInWindow == 0`

---

## 8. Database Schema & Persistence (`hazemtakl.db`, version 1)

```sql
CREATE TABLE reservations (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  server_id INTEGER,
  date_reserve TEXT NOT NULL,
  meal_type INTEGER NOT NULL,
  meal_name_ar TEXT NOT NULL,
  meal_name_fr TEXT,
  depot_name TEXT,
  status TEXT NOT NULL,
  verified_at TEXT NOT NULL,
  error_message TEXT,
  UNIQUE(date_reserve, meal_type)
);

CREATE TABLE scheduler_state (
  id INTEGER PRIMARY KEY CHECK (id = 1),
  last_reserved_date TEXT,
  next_scheduled_run_date TEXT,
  last_successful_sync TEXT,
  auto_reserve_enabled INTEGER NOT NULL DEFAULT 0,
  student_name TEXT,
  establishment_name TEXT,
  wilaya_code TEXT DEFAULT '05',
  depot_id INTEGER DEFAULT 51,
  exclude_saturday INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE activity_logs (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  action_type TEXT NOT NULL,
  status TEXT NOT NULL,
  title TEXT NOT NULL,
  details TEXT,
  created_at TEXT NOT NULL
);
```

---

## 9. Notifications & Background Tasks

- **Local Notifications (`NotificationService`):**
  - Channel ID: `hazemtakl_reservations`, Name: `حجوزات الإطعام الجامعي`, Importance: `HIGH`.
  - Notification IDs: `1001` (Success), `1002` (Partial Success), `1003` (Failure).
- **WorkManager (`SchedulerService` + `HazemtaklWorker`):**
  - Unique periodic work `hazemtakl_periodic_sync`, task `hazemtakl_check_and_book`, frequency `12 hours`, constraint `NetworkType.connected`, exponential backoff (`15 min` initial).
  - `HazemtaklWorker.execute()` checks:
    1. In-process re-entrancy guard + `SharedPreferences` 5-minute lock (`hazemtakl_worker_lock_until`).
    2. `auto_reserve_enabled == 1` and `hasActiveCredentials()`.
    3. Due check: skips if `todayStr < next_scheduled_run_date`.
    4. Connectivity check (returns `false` to trigger WorkManager retry if offline).
    5. Runs `checkAndBook3Days(isAutomatic: true)` and fires notification `1001`/`1002`/`1003`.

---

## 10. Error Handling & Network Behavior

- **`DioClient.executeWithRetry`:**
  - Timeouts: `20s` connect/send, `25s` receive.
  - Retries up to `3` times (`baseDelay = 900ms` × `2^attempt` + `0–400ms` jitter; honors `Retry-After` header on HTTP `429`).
  - Retryable errors: `429` (`RateLimitException`), `5xx` (`ServerException`), timeouts/DNS (`NetworkException`), offline (`NoInternetException`).
  - Non-retryable: `401` (`AuthException` — handled by `ProgresService.refreshSession`), `403` (`ForbiddenException`), `ValidationException`.

---

## 11. Existing Dependencies & Purposes (`pubspec.yaml`)

| Package | Purpose | Native Kotlin/Compose Equivalent |
|---|---|---|
| `flutter_riverpod` | State management & DI | Hilt + ViewModel + StateFlow |
| `dio` | HTTP client & retry wrapper | OkHttp3 + Retrofit2 |
| `flutter_secure_storage` | Encrypted credentials in Android Keystore | `security-crypto` (`EncryptedSharedPreferences`) |
| `sqflite` + `path` | Local SQLite persistence | Room (`androidx.room`) |
| `workmanager` | Periodic 12h background sync | AndroidX `WorkManager` |
| `flutter_local_notifications` | Android notification channel & alerts | `NotificationCompat` |
| `connectivity_plus` | Network availability check | `ConnectivityManager` |
| `shared_preferences` | Locale, biometric toggle, worker lock | `DataStore` / `SharedPreferences` |
| `local_auth` | Fingerprint/biometric gate | `androidx.biometric.BiometricPrompt` |
| `crypto` + `uuid` | HMAC-SHA256 `X-Signature` + UUID v4 `X-Nonce` | `javax.crypto.Mac` + `java.util.UUID` |
| `timezone` + `intl` | `Africa/Algiers` date math & formatting | `java.time.ZoneId.of("Africa/Algiers")` |

---

## 12. Approved HAZEM ROYAL Logo & Visual Design System

- **Official Logo Asset:** `assets/images/hazem_royal_logo.jpg` (must be preserved unaltered with `ContentScale.Fit` / `BoxFit.contain` and centered).
- **Color Palette (`HazemRoyalColors`):**
  - Primary Red: `#E60023`
  - Deep Red: `#A80018`
  - Dark Background: `#08080A`
  - Secondary Surface: `#151519`
  - Metallic Gold: `#D4AF37`
  - Bright Gold: `#FFD76A`
  - Pure White: `#FFFFFF`
  - Secondary Text: `#B8B8C2`
  - Border Dark: `#2B2B34`
  - Success Green: `#22C55E`
- **Typography:** `Cairo` (`assets/fonts/Cairo-Variable.ttf`) for crisp Arabic RTL + Latin legibility.
- **Signature UI Components:** Hard-edged offset-shadow cards (`RoyalLayeredCard`, `4dp` X/Y hard shadow, `5dp` start accent strip), skewed red+gold section headers (`RoyalSectionHeader`), diagonal red-to-gold dividers (`RoyalDiagonalDivider`), layered press-feedback CTA buttons (`RoyalActionButton`), and RTL-aware slide+fade transitions.

---

## 13. Existing Limitations, Unfinished Features & Known Bugs

1. **No Dynamic Restaurant List API (`NOT DOCUMENTED`):** Users must manually enter numeric `wilayaCode` and `depotId` in `SettingsScreen`.
2. **Release Signing Config:** `android/app/build.gradle.kts` currently sets `release` `signingConfig = signingConfigs.getByName("debug")` (no release keystore or `key.properties` is in the repository).
3. **Hardcoded Biometric Unlock Text:** `_BiometricGate` in `lib/app.dart` uses hardcoded `'Unlock HAZEM ROYAL'` instead of localized ARB strings.
4. **No Git History:** The workspace directory is not initialized as a Git repository.
5. **No Meal Cancellation Endpoint (`NOT DOCUMENTED`):** The app only fetches and submits reservations; cancellation is not implemented or documented in the API layer.
