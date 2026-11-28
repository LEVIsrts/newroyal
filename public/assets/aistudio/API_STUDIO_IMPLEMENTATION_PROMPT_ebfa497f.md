# API Studio Implementation Prompt – HAZEM ROYAL

You are a backend engineer tasked with extending the existing **PROGRES/ONOU** API to support the new features required by the HAZEM ROYAL mobile application.

## Existing API (must stay unchanged)
- `POST /authentication/v1/` – login, returns `progresToken` and `uuid`.
- `POST /loginpwebetu` – exchange token for ONOU token (HMAC‑SHA256 signed).
- `GET /infos/bac/{uuid}/individu` – student profile.
- `GET /infos/bac/{uuid}/dias` – DIAS data.
- `GET /meal-reservations/student` – list current reservations.
- `POST /reservemeal` – create reservation (HMAC signed body).

## New API Requirements
1. **GET /locations** – Returns a full list of university residences and central restaurants.
   - Optional Bearer token; if present, filter by student eligibility.
   - Response schema: array of `Location` objects (see `API_DATA_MODELS.json`).
2. **GET /students/{uuid}/eligible-locations** – Returns only locations the student may book.
   - Must use the same HMAC signing mechanism as other ONOU endpoints.
3. **DELETE /meal-reservations/{reservationId}`** – Cancel a reservation.
   - Requires Bearer token and HMAC headers (empty body).
   - Returns `{ "canceled": true, "message": "Reservation cancelled" }`.

## Data Model Additions (see `API_DATA_MODELS.json`)
- `Location` with fields: `id`, `nameAr`, `nameFr`, `wilaya`, `type` (`RESIDENCE`/`RESTAURANT`), `eligibleForAccommodation`, `bookingEligibility`.
- Extend `StudentProfile` with `eligibleForAccommodation` (bool) and `allowedDepotIds` (int array).

## Security & Signing
All new ONOU endpoints must accept the same HMAC‑SHA256 signature:
```
X‑Timestamp: <unix seconds>
X‑Nonce: <UUID v4>
X‑Signature: HMAC_SHA256(ts|nonce|payload, signingKey)
```
`payload` is the raw JSON body (empty string for GET/DELETE). The signing key is `pUzHUW2WX54uCzhO8JC2eQ6g1Ol21upw` (configurable via server settings).

## Error Handling
- `401` – Missing/invalid token.
- `403` – Signature mismatch or insufficient privileges.
- `404` – Resource not found.
- `429` – Rate limit (include `Retry‑After` header).
- `500‑511` – Server errors.

## Example cURL Commands
```bash
# Get all locations (public)
curl -X GET https://gs-api.onou.dz/api/locations

# Get eligible locations for a student (signed)
payload=""
ts=$(date +%s)
nonce=$(uuidgen)
sig=$(echo -n "${ts}|${nonce}|${payload}" | openssl dgst -sha256 -hmac "pUzHUW2WX54uCzhO8JC2eQ6g1Ol21upw" -binary | xxd -p)
curl -X GET https://gs-api.onou.dz/api/students/abcd-1234-efgh/eligible-locations \
  -H "Authorization: Bearer <onouToken>" \
  -H "X‑Timestamp: $ts" -H "X‑Nonce: $nonce" -H "X‑Signature: $sig"

# Cancel a reservation
payload=""
ts=$(date +%s)
nonce=$(uuidgen)
sig=$(echo -n "${ts}|${nonce}|${payload}" | openssl dgst -sha256 -hmac "pUzHUW2WX54uCzhO8JC2eQ6g1Ol21upw" -binary | xxd -p)
curl -X DELETE https://gs-api.onou.dz/api/meal-reservations/12345 \
  -H "Authorization: Bearer <onouToken>" \
  -H "X‑Timestamp: $ts" -H "X‑Nonce: $nonce" -H "X‑Signature: $sig"
```

## Deliverables
- Implement the three new endpoints with full OpenAPI documentation (see `openapi.yaml`).
- Add the `Location` table to the database and populate it with official university data.
- Extend the `StudentProfile` endpoint to return the new eligibility fields.
- Ensure HMAC signing verification is reused from existing `/reservemeal` logic.
- Write unit‑tests covering happy path, signature failures, and permission errors.

---
**Please generate the updated OpenAPI specification (`openapi.yaml`) reflecting these changes.**