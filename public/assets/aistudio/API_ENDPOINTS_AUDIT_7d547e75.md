# API Endpoints Audit – HAZEM ROYAL Android/Kotlin Project

## Overview
This document lists every HTTP endpoint that the **Flutter** client (mirrored in the Android/Kotlin project) interacts with. The Kotlin side currently contains only a thin `MainActivity` that embeds the Flutter UI, so all network calls are implemented in Dart.

## Auth & Session Management
| Method | URL (base + path) | Purpose | Headers | Request Body | Response | Notes |
|---|---|---|---|---|---|---|
| **POST** | `https://progres.mesrs.dz/api/authentication/v1/` | PROGRES login – obtain `progresToken` and `uuid`. | `Content-Type: application/json`, `User-Agent: WebEtu/2.1.4 (Linux; Android 13; Build/TP1A.220624.014)`, `Accept: application/json, text/plain, */*` | `{ "username": "<matricule>", "password": "<pwd>" }` | `{ "token": "<progresToken>", "uuid": "<uuid>", "wilaya": "<wilaya>", "etablissementId": "<id>", "expirationDate": "<ISO>" }` | Errors: 401 → AuthException, 403 → ForbiddenException, 429 → retry‑after handling. |
| **POST** | `https://gs-api.onou.dz/api/loginpwebetu` | Exchange PROGRES token for ONOU token. | X‑Timestamp, X‑Nonce, X‑Signature (HMAC‑SHA256 with key `pUzHUW2WX54uCzhO8JC2eQ6g1Ol21upw`), `User-Agent: okhttp/4.12.0`, `Accept`, optional `Authorization: <rawToken>` | `{ "uuid": "<uuid>", "token": "<progresToken>", "wilaya": "<wilaya>", "residence": 0 }` (JSON string) | `{ "token": "<onouToken>" }` (or plain token string) | HMAC headers computed from payload `ts|nonce|body`. |

## Student & Profile
| Method | URL | Purpose | Headers | Request Body | Response |
|---|---|---|---|---|---|
| **GET** | `https://progres.mesrs.dz/api/infos/bac/{uuid}/individu` | Fetch student profile details. | `Authorization: Bearer <progresToken>`, `User-Agent` as above | – | `{ "nom": "...", "prenom": "...", "matricule": "...", "etablissementId": "...", ... }` |
| **GET** | `https://progres.mesrs.dz/api/infos/bac/{uuid}/dias` | Additional student DIAS data (e.g., eligibility). | Same as above | – | JSON with DIAS fields. |

## Meal Reservation (ONOU)
| Method | URL | Purpose | Headers | Body | Response |
|---|---|---|---|---|---|
| **GET** | `https://gs-api.onou.dz/api/meal-reservations/student` | Retrieve existing reservations for the logged‑in student. | `Authorization: Bearer <onouToken>`, HMAC headers (empty body) | – | List of reservation objects `{ id, date, mealType, depotId, status, ... }` |
| **POST** | `https://gs-api.onou.dz/api/reservemeal` | Create a new reservation. | HMAC headers (payload JSON), `Authorization: Bearer <onouToken>`, `Content-Type: application/json` | `{ "uuid": "<uuid>", "dateReserve": "YYYY-MM-DD", "mealType": "LUNCH", "wilaya": "<wilaya>", "depotId": <int> }` | `{ "accepted": true, "message": "Reservation confirmed" }` or error object. |

## Missing / Proposed Endpoints
| Desired Feature | Suggested Endpoint | Method | Request | Response |
|---|---|---|---|---|
| Full directory of university residences & restaurants | `/locations` (or `/establishments`) | **GET** | `Authorization: Bearer <onouToken>` (optional) | List of locations with fields: `id`, `nameAr`, `nameFr`, `wilaya`, `type` (RESIDENCE/RESTAURANT), `eligibleForAccommodation`, `bookingEligibility` |
| Student‑specific eligible locations | `/students/{uuid}/eligible-locations` | **GET** | `Authorization: Bearer <onouToken>` | Filtered list of locations the student may book, based on residence status, accommodation eligibility, etc. |
| Cancel a reservation | `/meal-reservations/{reservationId}` | **DELETE** | `Authorization: Bearer <onouToken>` | `{ "canceled": true, "message": "Reservation cancelled" }` |

---
*All endpoints above are derived from the Flutter code (`lib/core/constants/api_constants.dart`, `progres_api_datasource.dart`). The Kotlin project contains only the Flutter embedding (`MainActivity.kt`). No additional network code was found.*