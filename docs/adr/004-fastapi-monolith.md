# ADR 004 · Start with one FastAPI backend

Accepted on 5 December 2026. Supersedes ADR 001 for backend deployment and language. The device routing and pairing decisions in ADR 002 and ADR 003 still apply.

## Decision

Ship one Python process containing routing, analytics, encrypted pairing and intelligence modules. A desktop developer can start it against SQLite. The Android app works independently. Next.js remains the browser gateway and owns Google identity and Gmail consent. Kotlin and Jetpack Compose retain the existing phone UI.

| Module | Owns | Boundary |
| --- | --- | --- |
| Routing | Synthetic inbox, outbox and worker history | Its application uses the Inbox and EventSink protocols. Inbox and outbox commit in one transaction. |
| Analytics | Receipts and counts by lane and category | Accepts a v1 routed event. Its primary key makes redelivery idempotent. |
| Pairing | Capability digests, expiry and one opaque envelope per pair | The use case accepts a Mailboxes protocol. Only clients hold the content key. |
| Intelligence | Classifier, Python training/export, topic grouping and extractive briefings | Pure functions and versioned JSON weights. It consumes synthetic rows on the backend. Device inference uses packaged assets. |
| Android | Device consent, local inbox, original thread identity, native alerts and review scheduling | Private SQLite, Android Keystore and the Android notification APIs. |
| Next.js | Five web views, same-origin proxy, OAuth and browser-side decryption | Uses the backend v1 HTTP contract. OAuth tokens and device content keys stay outside the domain modules. |

Domain and application modules import neither FastAPI nor SQLAlchemy. Concrete storage adapters sit next to their owning module. The composition root in `backend/nexus/bootstrap.py` connects each port. The HTTP entry point in `main.py` handles validation and transport status codes. The infrastructure package owns connection setup only.

## Persistence and delivery

The laptop creates three SQLite files, one per persistence owner. With `DATABASE_URL`, the same adapters select the existing PostgreSQL schemas `routing`, `insights` and `pairing`. The database types and keys are compatible with the previous slice, including pending outbox rows and existing encrypted mailboxes. Each module queries its own tables. PostgreSQL users and credentials should be set per deployment before an external release.

A background task invokes the analytics port in-process. The receipt commits before the publisher marks an event delivered. A shutdown or lost acknowledgement may redeliver it. The receipt's unique key preserves the total. Each process uses a single lifespan worker. Run one API worker for this initial release. The scheduler wakes every three seconds. Android WorkManager independently defaults to 30 minutes.

The existing Android SQLite file and schema stay in place. A Room DAO migration can be introduced separately with versioned migration fixtures. This change does not open, recreate or export the user's existing on-device database during upgrade.

## Extraction into a hybrid backend

Start with analytics if there is a concrete scaling or ownership reason. Implement the published `acceptRoutedEvent` and `getMetrics` contracts in NestJS against its own schema. Run the same contract and replay suites against both implementations. Backfill or dual-read a synthetic snapshot for comparison. Swap the EventSink binding for an HTTP publisher and cut over the metrics route. Preserve the outbox until acknowledgements return from the new consumer. Roll back by restoring the previous binding. Keep Python responsible for model training, semantic grouping and summarization. No message broker is required for the current workload.

## Consequences

The local install no longer needs a database server, separate service ports or Docker. One backend failure can temporarily affect all laptop features. The phone continues to collect and route eligible notifications locally. The optional PostgreSQL Compose profile uses the original named volume. A switch from PostgreSQL to the default SQLite directory starts a distinct local dataset. To keep existing mailboxes and history, select the original PostgreSQL database explicitly.
