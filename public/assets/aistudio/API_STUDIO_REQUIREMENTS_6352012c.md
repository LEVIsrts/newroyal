# API Studio Requirements – HAZEM ROYAL

## 1. Overview
The Android/Kotlin app is a thin Flutter embed; all network logic lives in the Dart layer. To support the new **Persona 5‑inspired** redesign and the planned native Kotlin implementation, the backend must expose a complete, well‑documented API.

## 2. Existing Endpoints (must remain unchanged)
| Method | Path | Purpose |
|---|---|---|
| POST | `/authentication/v1/` | PROGRES login – returns `progresToken`, `uuid`, `wilaya`, `etablissementId`.
| POST | `/loginpwebetu` | Exchange PROGRES token for ONOU token (HMAC‑signed).
| GET  | `/infos/bac/{uuid}/individu` | Student profile data.
| GET  | `/infos/bac/{uuid}/dias` | DIAS / eligibility data.
| GET  | `/meal-reservations/student` | List current reservations.
| POST | `/reservemeal` | Create a new reservation (signed body).

These must keep the same request/response contracts (including HMAC signing, headers, and error codes) because the Flutter client depends on them.

## 3. New Required Endpoints
### 3.1 Full Locations Directory
- **Path:** `/locations` (or `/establishments`)
- **Method:** GET
- **Auth:** Optional Bearer `onouToken` (if provided, filter by student eligibility).
- **Response:** JSON array of location objects:
```json
[
  {
    "id": 51,
    "nameAr": "مطعم 1",
    "nameFr": "Restaurant 1",
    "wilaya": "05",
    "type": "RESTAURANT",
    "eligibleForAccommodation": false,
    "bookingEligibility": true
  },
  {
    "id": 102,
    "nameAr": "سكن جامعة 2",
    "nameFr": "Residence 2",
    "wilaya": "06",
    "type": "RESIDENCE",
    "eligibleForAccommodation": true,
    "bookingEligibility": false
  }
]
```
- **Notes:** Must include Arabic and French names, wilaya code, type enum, and two boolean flags.

### 3.2 Student‑Specific Eligible Locations
- **Path:** `/students/{uuid}/eligible-locations`
- **Method:** GET
- **Auth:** Bearer `onouToken`
- **Response:** Same schema as `/locations` but filtered to only locations the student can book (based on residence status, accommodation eligibility, etc.).
- **Purpose:** Replaces the hard‑coded default depot (`defaultDepotId = 51`).

### 3.3 Cancel Reservation
- **Path:** `/meal-reservations/{reservationId}`
- **Method:** DELETE
- **Auth:** Bearer `onouToken`
- **Response:**
```json
{ "canceled": true, "message": "Reservation cancelled" }
```
- **Notes:** Required for UI to allow users to remove a pending reservation.

## 4. Data Model Extensions
- **Location** object (new) with fields listed above.
- **Eligibility** flags must be added to the student profile response (`eligibleForAccommodation`, `allowedDepotIds`).
- Update OpenAPI spec accordingly (see `openapi.yaml`).

## 5. Security & Signing
- All new ONOU endpoints must accept the same **HMAC‑SHA256** signing mechanism (`X‑Timestamp`, `X‑Nonce`, `X‑Signature`) as `/reservemeal`.
- The signing key remains `pUzHUW2WX54uCzhO8JC2eQ6g1Ol21upw` (configurable via server settings).
- Provide clear error codes: `401` (unauth), `403` (forbidden), `404` (not found), `429` (rate‑limit with `Retry‑After`).

## 6. Documentation Deliverables
- Full OpenAPI 3.0 spec (`openapi.yaml`).
- Example cURL commands for each new endpoint.
- Mapping table from Flutter request objects to JSON schema.
- Migration guide for the upcoming native Kotlin implementation.

---
*Prepared for direct upload to Google AI Studio.*