# NEXUS

NEXUS is an offline-first Android notification inbox. It groups updates from different apps, scores them on your phone, and lets you decide which apps, people, and topics deserve an alert. Tap a conversation to expand it. Double-tap a message to return to its source app.

The companion web app includes a seven-notification demo you can explore before connecting a phone or signing in. If you pair a phone, it can share encrypted category totals with your browser.

[Try the web demo](#try-the-web-demo) · [Build the Android app](#build-the-android-app) · [Contribute](#contribute) · [MIT License](LICENSE)

![NEXUS web dashboard showing seven sample notifications, four priority alerts, a channel breakdown, and an unpaired Android device.](docs/assets/nexus-demo.png)

## What you can do

- **Triage notifications on Android.** The local classifier recognizes jobs, work, finance, security, and AI/tech updates. A score of 80 or above enters the priority lane. Set per-app priorities, add words to promote or quiet, or opt into a sender ranking that learns from alerts you open and dismiss.
- **Follow conversations.** The Alerts view groups eligible SMS notifications into threads. Sending texts and managing carrier SMS/MMS remain with your messaging app.
- **Review mail.** Google sign-in and Gmail access are separate choices. Connecting read-only Gmail adds inbox counts and a ranked list of recent senders and subjects.
- **Explore the laptop dashboard.** Home, Alerts, Mail, Analytics, and Settings share a responsive layout. Search the sample inbox, expand its two-message SMS thread, or replay the batch to see duplicate handling in action.

## Try the web demo

Clone the repository or choose **Code → Download ZIP** on GitHub and extract it. Open a terminal at the repository root. The local launcher supports macOS and Linux with **Python 3.12** and **Node.js 22.12 or later**.

```sh
python3 -m venv .venv
.venv/bin/python -m pip install -r backend/requirements.txt
npm ci
.venv/bin/python scripts/dev.py
```

Open [NEXUS on localhost](http://localhost:4310). Choose **Home → Review priority** to see the four highest-scoring samples, or **Alerts → SMS** to expand **Project handoff**. The demo runs with SQLite and requires neither Docker nor Google credentials.

The launcher starts Next.js on port 4310 and FastAPI on port 4101, both on loopback. Local data lives in `.local/nexus/`. Press **Ctrl+C** to stop both processes. For development with file watching, run `.venv/bin/python scripts/dev.py --reload`.

## Build the Android app

Use **JDK 17**, **Android SDK Platform 34**, **Build Tools 34.0.0**, and **Platform Tools**. Open the [Android project](android/) in Android Studio, or use the included Gradle wrapper from the repository root:

```sh
cd android
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

The debug APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`. To install it on an Android 8.0+ device or emulator, run the following from the `android/` directory, replacing `SERIAL` with an identifier from `adb devices`:

```sh
adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

Start with mock data, or enable **Local capture** in Settings and grant **Android notification access**. **Capture status** shows what was saved or skipped. Local routing and review work with the laptop switched off. Android controls the timing of background reviews, which default to every 30 minutes.

### Privacy and device pairing

Android makes eligible notifications available to NEXUS after they are posted. By default, the local inbox shows the app name and category. **Show sender and message** opts into keeping additional text on the phone for seven days. The listener skips detected one-time codes and can issue a generic code alert. Detection is pattern-based. **Settings → Storage & data** lets you redact saved text or clear learned senders.

To see phone totals on your laptop:

1. Start the web app, connect your development phone over USB, and run `adb -s SERIAL reverse tcp:4310 tcp:4310`.
2. On the laptop, open **Settings → Sync → Create pairing code**. Transfer the code privately to **Laptop pairing** on the phone and tap **Pair and share counts**.
3. Tap **Run review now** on the phone, then **Read phone totals** on the laptop. The phone encrypts category counts and the browser decrypts them. Notification text, sender names, and codes stay out of the snapshot.

Pairing lasts up to 24 hours. Reloading the browser discards its key. Use **Revoke pairing** on the laptop or **Forget laptop** on the phone to stop sharing. [Pairing protocol and trust model](docs/adr/003-trust-and-pairing.md)

## How the project fits together

| Location | Responsibility |
| --- | --- |
| [android/](android/) | Kotlin and Jetpack Compose app, local SQLite inbox, notification listener, Android Keystore, and WorkManager reviews |
| [apps/web/](apps/web/) | Next.js client, Google and Gmail consent, and browser-side decryption |
| [backend/nexus/](backend/nexus/) | Python/FastAPI modular monolith for routing, analytics, intelligence, and encrypted pairing |
| [ai/](ai/README.md) | Reproducible Python training on synthetic data and model weights for offline inference |
| [packages/contracts/](packages/contracts/) | Versioned OpenAPI contract, shared types, routing rules, and demo fixtures |

Each backend module owns its data and exposes application interfaces independent of FastAPI. Routing saves an inbox item and its pending event together. Analytics uses the event ID to prevent double counting when delivery is retried. The versioned HTTP contract provides a migration path for moving individual modules to NestJS later. [Architecture decision](docs/adr/004-fastapi-monolith.md) · [OpenAPI v1](packages/contracts/openapi/v1.json) · [Roadmap](docs/roadmap.md)

**Optional integrations.** To use PostgreSQL, install `backend/requirements-postgres.txt` into the virtual environment and set `DATABASE_URL`. For the containerized local stack, stop the native launcher and run `docker compose up --build -d`. The self-hosting guide covers Google client registration, HTTPS, access control, backups, and Android release signing. [Self-hosting guide](docs/production.md)

<details>
<summary>Configure Google for local development</summary>

For the web app, set `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `NEXUS_ORIGIN=http://localhost:4310`, and `NEXUS_SESSION_KEY` in the launcher environment. Use 32 random bytes encoded as 64 hexadecimal characters for the session key. Register `http://localhost:4310/api/google/callback` as the web client's redirect URI and restart the launcher.

For Android, register `dev.nexus.hub` and the development certificate fingerprint in the same Google project. Set the public web client ID via the Gradle property `nexusGoogleWebClientId`. Use a device with Google Play services. Choose **Sign in with Google**, then **Connect read-only Gmail** if you want mailbox access.

</details>

## Contribute

Fork the repository, create a branch, and open a pull request describing the change and how you tested it. For a UI change, include a screenshot using mock data. For a routing change, include a synthetic notification and the category or score you expect.

After the local setup, run the checks that cover your change:

```sh
.venv/bin/python -m pip install -r backend/requirements-test.txt
npm test
.venv/bin/python ai/train.py --check
npm run build
npm run test:web
```

Run `npm run test:integration` with the local app running. Android changes can be checked with `./gradlew :app:testDebugUnitTest :app:lintDebug` from `android/`. For notification-volume tests, eight [mock Android apps](android/mocks/) provide 600 synthetic notifications and a 400-message mailbox. The [bulk test runner](scripts/mock_test.py) clears NEXUS app data and requires a disposable emulator.

See the [verification record](docs/verification.md) for tested scenarios and known gaps, including live Gmail authorization and device-specific background behavior.

## License

NEXUS is available under the **MIT License**. You may use, modify, and redistribute it, including commercially. Keep the copyright and permission notice with copies or substantial portions of the software. [Full license text](LICENSE)
