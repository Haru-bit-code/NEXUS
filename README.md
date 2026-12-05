# NEXUS

An Android-first communication inbox with a responsive laptop client. The first slice routes a shared seven-event mock batch into four priority, two grouped and one quiet signal. The two SMS samples form one expandable conversation. Android can also observe supported real notifications locally after explicit consent.

## Run the laptop workspace

Use Python 3.12 and Node 22.12 or later. Run these commands from the repository root on macOS or Linux:

```sh
python3 -m venv .venv
.venv/bin/python -m pip install -r backend/requirements.txt
npm ci
.venv/bin/python scripts/dev.py
```

Open [the laptop workspace](http://localhost:4310). The launcher builds Next.js, starts one FastAPI process on port 4101 and serves the web client on port 4310. Both bind to loopback. Ctrl-C stops both. The first run seeds seven synthetic signals in `.local/nexus/`; future runs reuse these SQLite files. Use `NEXUS_DATA_DIR` to choose another local directory. For active editing, the launcher also supports `--reload` on systems that support file watching.

The Android APK runs its own inbox, rules, model and worker with the laptop and Docker stopped. For a laptop-only demo, the phone is optional.

1. In **Home**, open **Review priority** to see the 80+ lane.
2. In **Alerts**, select **SMS** and expand **Project handoff** to see the two messages.
3. Open **Analytics** for the category breakdown. **Settings → Replay sample batch** reprocesses the seven inputs and reports duplicates.
4. **Mail** shows labeled examples. A separately authorized Gmail connection can show real inbox counts. Phone snapshots appear in **Settings → Device pairing**.

The sage colors, liquid mark, moving contour lines, glass panels and five destinations follow the written design brief. The referenced chat supplied no original image files for pixel matching. Web motion respects reduced-motion preferences.

## Build and run Android

Use JDK 17 and Android SDK Platform 34, Build Tools 34.0.0 and Platform Tools. The project includes Gradle Wrapper 8.7. Open `android/` in Android Studio or run the following from that directory:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

The APK is at `android/app/build/outputs/apk/debug/app-debug.apk` relative to the repo. Install it on a chosen development device with `adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk` from `android/`. Android 8.0 or later is required. Initial launch uses mock data. The deterministic classifier, inbox, SMS examples and worker history run locally.

**To try device capture**, open Settings, select **This phone**, enable **Local capture**, then grant **Android notification access** in system settings. Supported notifications arriving afterward appear under Alerts. A score of 80 or above enters the priority lane. The separate notification switch can mirror a generic priority alert. Calls and alarms retain their native alert. Device rows store generic labels and hashed group identifiers. Source notification text and one-time codes stay out of the database. Disabling local capture stops new observations. Normal worker sweeps expire existing device rows after seven days.

**To pair over USB**, enable USB debugging on your chosen development phone and run `adb -s SERIAL reverse tcp:4310 tcp:4310`. Open the laptop app at `http://localhost:4310`. In Settings choose **Create pairing code**, reveal it and transfer it privately to the phone. Paste the code under **Laptop pairing** and tap **Pair and share counts**. Use **Run review now** on Android and **Read phone totals** on the laptop. A scheduled review also updates the latest encrypted totals. The default interval is 30 minutes. Use **Revoke pairing** or **Forget laptop** to stop sharing. A browser reload requires a new pairing.

## Optional Google configuration

The default build has no credentials. To enable web identity in your own development environment, set `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `NEXUS_ORIGIN` and `NEXUS_SESSION_KEY` in the local process environment (or an ignored `.env` file for Compose). The session key is 32 random bytes encoded as 64 hexadecimal characters. Register the exact callback `http://localhost:4310/api/google/callback` for this loopback configuration. Restart the web client after configuring it. Use a development project and approved test users for Gmail's restricted read-only scope.

For Android, register the Android package `dev.nexus.hub` and your development signing certificate in the same Google project. Supply the public web client ID with Gradle property `nexusGoogleWebClientId`. No Android client secret belongs in the app. Use a device with Google Play services. In Settings, **Sign in with Google** selects an identity. **Connect read-only Gmail** separately authorizes access to inbox counts. Google credentials, message bodies and OAuth tokens are never included in paired snapshots.

## Backend architecture

Routing, Analytics, Pairing and Intelligence run in one Python/FastAPI application. Application protocols isolate domain logic from HTTP and database adapters. Routing commits its inbox row and pending event atomically. Analytics consumes the versioned event idempotently. PostgreSQL and local SQLite use separate module-owned tables. The browser reads the same inbox, metrics, history and encrypted mailbox shapes as the earlier slice.

The independent [OpenAPI v1 contract](packages/contracts/openapi/v1.json) is served at [the backend reference](http://127.0.0.1:4101/docs). The Python intelligence module trains a small synthetic classifier and exports versioned weights. Kotlin loads them from APK assets and runs inference on the phone. The new read-only `GET /api/briefing` groups the demo inbox by classifier topic and extracts a headline for each group. The existing five screens and thread grouping are preserved.

## Optional PostgreSQL and Docker

For an existing PostgreSQL 16 installation, install `backend/requirements-postgres.txt` into the same virtual environment and set `DATABASE_URL` before starting the launcher. Use a PostgreSQL URL for the NEXUS database. A new installation needs permission to create schemas. The adapter uses the former router, analytics and pairing schemas, including existing pending events and unexpired mailboxes. Switching to the SQLite default creates a separate demo dataset.

An optional Compose stack runs PostgreSQL, one FastAPI container and Next.js. With the native launcher stopped, run `docker compose up --build -d`. It publishes only the laptop port on loopback. `docker compose down` keeps the database volume. When upgrading an old Compose project, stop the former NestJS router and analytics containers before starting FastAPI on their database. Compose can remove the retired containers with `--remove-orphans`. The project and database volume names are unchanged.

## Tests and repository map

```sh
.venv/bin/python -m pip install -r backend/requirements-test.txt
npm test
python3 ai/train.py --check
npm run build
# With the local launcher already running
npm run test:integration
```

The optional prior-schema test requires `backend/requirements-postgres.txt` and `NEXUS_TEST_PG_URL` pointing to an **empty disposable PostgreSQL database**. It installs the earlier table definitions, exercises pending-event replay and reuses an active encrypted mailbox. It refuses to modify existing NEXUS schemas. For Android, run `./gradlew :app:assembleDebug :app:testDebugUnitTest` from `android/`.

| Directory | Responsibility |
| --- | --- |
| android | Kotlin/Compose clients, local SQLite, notification listener, WorkManager, Keystore and offline inference |
| apps/web | Existing Next.js views, OAuth gateway and browser decryption |
| backend/nexus | Python composition root, HTTP adapter and application modules |
| backend/tests | Backend, OpenAPI, migration, persistence and model regression tests |
| packages/contracts | Independent OpenAPI v1, web types and shared mobile assets |
| ai | Reproducible synthetic training corpus and model export |
| tests | Browser-facing HTTP integration suite |
| docs | Decision records, roadmap, compatibility and verification |

Read the [current architecture decision](docs/adr/004-fastapi-monolith.md), [roadmap](docs/roadmap.md), [service contracts](docs/contracts.md), [device routing](docs/adr/002-device-routing.md), [identity and pairing](docs/adr/003-trust-and-pairing.md), [model notes](ai/README.md) and [verification record](docs/verification.md).

## Scope of this slice

The laptop inbox and its routing analytics are synthetic. Encrypted phone sync shares category counts only. SMS views read eligible notification threads and demo conversations. Full SMS/MMS handling, send/reply, Gmail message bodies, production multiuser directories, release signing, internet deployment and device-fleet validation remain outside this first slice.
