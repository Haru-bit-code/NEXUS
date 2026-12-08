# NEXUS

NEXUS is an offline-first Android inbox for notifications, SMS notification threads and mail. It scores incoming alerts on the phone, groups related updates and lets you choose which ones deserve an alert. On Android, tap a conversation to expand it or double-tap a message to open its source app. The destination depends on the action supplied by that app.

| To try NEXUS | Start here | What you’ll see |
| --- | --- | --- |
| Explore on a laptop | [Run the laptop workspace](#run-the-laptop-workspace) | Seven labeled sample signals, including a two-message SMS conversation. The demo runs with SQLite and needs no Google account. |
| Use it on a phone | [Build and run Android](#build-and-run-android) | Start with mock data, then enable capture for eligible notifications on your own phone. The inbox and classifier work offline. |
| See phone activity on the laptop | [Pair the phone and laptop](#pair-the-phone-and-laptop) | An opt-in, encrypted snapshot of category totals. Sender names and message text stay on the phone. |
| Work on the project | [Backend architecture](#backend-architecture) · [Tests and repository map](#tests-and-repository-map) | A FastAPI modular monolith, a Next.js web client and a native Kotlin/Jetpack Compose app. |

## Run the laptop workspace

Use Python 3.12 and Node.js 22.12 or later. From the repository root on macOS or Linux, install the dependencies and start the app.

```sh
python3 -m venv .venv
.venv/bin/python -m pip install -r backend/requirements.txt
npm ci
.venv/bin/python scripts/dev.py
```

Open [the laptop workspace](http://localhost:4310). The launcher builds Next.js, starts one FastAPI process on port 4101 and serves the web client on port 4310. Both bind to loopback. Ctrl-C stops both. The first run seeds four priority, two grouped and one quiet signal in `.local/nexus/`; future runs reuse these SQLite files. Use `NEXUS_DATA_DIR` to choose another local directory. For active editing, the launcher also supports `--reload` on systems that support file watching.

The Android APK runs its own inbox, rules, model and worker with the laptop and Docker stopped. For a laptop-only demo, the phone is optional.

1. In **Home**, choose **Review priority** to see the 80+ lane.
2. In **Alerts**, select **SMS** and expand **Project handoff** to see the two messages. A conversation can be archived in this browser.
3. Open **Analytics** for lanes, categories and senders. **Settings → Routing → Replay sample batch** reprocesses the seven inputs and reports duplicates.
4. **Mail** shows labeled examples. A separately authorized Gmail connection shows inbox counts and ranks the sender and subject of recent mail. Pair a phone under **Settings → Sync** to see its category totals.

The dark liquid-glass layout follows the supplied web design, with a full sidebar from 1200 px, an icon rail from 768 px and a bottom bar below that. ⌘K or Ctrl K focuses search. The moving background can be switched off under **Settings → General** and respects reduced-motion preferences.

## Build and run Android

Use JDK 17 and Android SDK Platform 34, Build Tools 34.0.0 and Platform Tools. The project includes Gradle Wrapper 8.7. Open `android/` in Android Studio or run the following from that directory:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

The APK is at `android/app/build/outputs/apk/debug/app-debug.apk` relative to the repo. Install it on a chosen development device with `adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk` from `android/`. Android 8.0 or later is required. Initial launch uses mock data. The deterministic classifier, inbox, SMS examples and worker history run locally.

**To try device capture**, open Settings, enable **Local capture** (the app switches to **This phone**), then grant **Android notification access**. For an APK installed from a file on Android 13 or later, first allow restricted settings from the app's **App info** menu. **Capture status** shows whether each requirement is met and how many notifications were saved or skipped. By default rows show the app name and category. **Show sender and message** additionally keeps that text on the phone for seven days. One-time codes detected by pattern are skipped and long numbers are masked. The filter cannot recognise every format.

**To personalise ranking**, each person sets **My priorities** and **App priorities** on their own phone, with optional always-priority and keep-quiet words. These stay on the device and apply to new notifications.

### Pair the phone and laptop

Enable USB debugging on your chosen development phone and run `adb -s SERIAL reverse tcp:4310 tcp:4310`. Open the laptop app at `http://localhost:4310`. Under **Settings → Sync** choose **Create pairing code**, reveal it and transfer it privately to the phone. Paste the code under **Laptop pairing** and tap **Pair and share counts**. Use **Run review now** on Android and **Read phone totals** on the laptop. A scheduled review also updates the latest encrypted totals. The default interval is 30 minutes. Use **Revoke pairing** or **Forget laptop** to stop sharing. A browser reload requires a new pairing.

The pairing lasts up to 24 hours. Phone and laptop can each keep using their local inbox when disconnected.

## Learned priority list

Turn on **Learn my priorities** under Android **Settings → AI & prioritization**. NEXUS then counts, per sender, which alerts you open and which you swipe away, and shows the ranking under **Your priority list** on Home (with **This phone** selected). You can set any sender to High or Low. It uses counting rules, stores names and counts without message text, and stays on the phone. With Gmail configured as below, **Refresh Gmail counts** also adds recent senders to the same list.

Under **Settings → Storage & data**, use **Remove stored message text** to redact saved alerts or **Forget what was learned** to clear learned senders.

## Mock apps for testing

`android/mocks` builds eight stand-in apps (Mock Gmail, WhatsApp, Slack, LinkedIn, Bank, Amazon, Instagram and News) holding 600 invented notifications and a 400-message mailbox. Open one and tap **Send next 20 notifications**. `scripts/mock_data.py` regenerates the content. The automated run clears NEXUS data and therefore only accepts an emulator:

```sh
cd android && ./gradlew :app:assembleDebug :mocks:assembleDebug && cd ..
python3 scripts/mock_test.py bulk emulator-5554
python3 scripts/mock_test.py habits emulator-5554
```

The mailbox reaches NEXUS through a receiver that exists only in debug builds and accepts only the adb shell. It exercises parsing and scoring, not Google sign-in or the Gmail API.

## Production setup

[Running NEXUS for your group](docs/production.md) covers the Google project, the HTTPS server with required sign-in, backups and the signed Android release.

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
npm run test:web
# With the local launcher already running
npm run test:integration
```

The optional prior-schema test requires `backend/requirements-postgres.txt` and `NEXUS_TEST_PG_URL` pointing to an **empty disposable PostgreSQL database**. It installs the earlier table definitions, exercises pending-event replay and reuses an active encrypted mailbox. It refuses to modify existing NEXUS schemas. For Android, run `./gradlew :app:assembleDebug :app:testDebugUnitTest` from `android/`.

| Directory | Responsibility |
| --- | --- |
| android | Kotlin/Compose clients, local SQLite, notification listener, WorkManager, Keystore and offline inference |
| apps/web | Next.js views, OAuth gateway and browser decryption |
| backend/nexus | Python composition root, HTTP adapter and application modules |
| backend/tests | Backend, OpenAPI, migration, persistence and model regression tests |
| packages/contracts | Independent OpenAPI v1, web types and shared mobile assets |
| ai | Reproducible synthetic training corpus and model export |
| tests | Browser-facing HTTP integration suite |
| docs | Decision records, roadmap, compatibility and verification |

Read the [current architecture decision](docs/adr/004-fastapi-monolith.md), [roadmap](docs/roadmap.md), [service contracts](docs/contracts.md), [device routing](docs/adr/002-device-routing.md), [identity and pairing](docs/adr/003-trust-and-pairing.md), [model notes](ai/README.md) and [verification record](docs/verification.md).

## Scope of this slice

The laptop inbox and its routing analytics are synthetic. Encrypted phone sync shares category counts only. SMS views read eligible notification threads and demo conversations. Full SMS/MMS handling, send/reply, Gmail message bodies, per-person server data and device-fleet validation remain outside this scope. A production setup and release signing are provided, but nothing has been deployed.
