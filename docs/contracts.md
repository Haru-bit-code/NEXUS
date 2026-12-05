# Backend and client contracts

The independent OpenAPI 3.1 document in [packages/contracts/openapi/v1.json](../packages/contracts/openapi/v1.json) defines the Python backend and the future NestJS compatibility surface. FastAPI serves the committed document at `/openapi.json` and its interactive reference at `/docs`. Neither client needs FastAPI models or framework-generated types to consume the protocol.

| Next.js gateway | Backend operation | Owner |
| --- | --- | --- |
| GET /api/inbox | GET /v1/inbox | Routing. Demo items, pending count and recent dispatches. |
| POST /api/replay | POST /v1/demo/replay | Routing. Empty body, fixed synthetic batch, stable event IDs. |
| GET /api/analytics | GET /v1/analytics | Analytics. Lane and category totals. Missing entries represent zero. |
| GET /api/briefing | GET /v1/briefing | Intelligence. Synthetic topic groups with an extractive headline and traceable event IDs. |
| Internal only | PUT /internal/v1/routed | Analytics. Idempotent version-1 event consumer. The monolith normally calls its application port directly. |
| POST /api/pair | POST /v1/pair | Pairing. Creates a 24-hour mailbox and returns a bearer capability. |
| GET, PUT, DELETE /api/pair | GET, PUT, DELETE /v1/pair | Pairing. Read, replace or revoke one encrypted mailbox. |
| POST /api/google/login or /connect | Owned by Next.js | Identity and separate Gmail read-only consent. Callback validates state, PKCE exchange, nonce and identity. |
| GET /api/google/status or /inbox | Owned by Next.js | Session state or authorized Gmail INBOX counts. |
| POST /api/google/disconnect or /logout | Owned by Next.js | Removes local Gmail material or the session. |

The event contains exactly `version`, `eventId`, `category` and `lane`. The consumer acknowledges a repeated ID without increasing counts. The demo ingestion surface accepts only known sample IDs.

The Android pairing code and wire format are unchanged. Clients exchange a bearer, a separate content key and the relay URL privately. Only a digest of the bearer is stored. An envelope contains `v`, `iv` and `box`. The IV is 12 bytes, and the AES-GCM ciphertext ends with a 16-byte tag. Clients encrypt only the six allowed category totals. Phone text, codes, sender names and package identifiers are excluded. Unknown or expired mailboxes return 404. Revocation is idempotent for a well-formed capability.

## Contract changes

Add compatible operations or optional fields under v1 only after client compatibility checks. Treat new required fields, different enum meanings, stricter accepted inputs and changed status codes as potential breaking changes. Introduce a new major contract alongside v1 before cutting consumers over. The contract tests compare mounted operations, validate real HTTP responses against the independent JSON Schemas and exercise representative rejected requests. The original browser-facing integration suite runs unchanged against the new implementation.
