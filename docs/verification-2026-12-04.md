# Local verification

Tested on 4 December 2026 with synthetic inputs. The Android runtime target was an isolated API 34 ARM64 emulator. Docker published Next.js on the laptop loopback interface at port 4310.

| Check | Observed result |
| --- | --- |
| Service build and unit tests | Both NestJS TypeScript entry points compiled. All five Node tests passed, covering threshold boundaries, categories, the critical override, sample replay, grouping, a lost acknowledgement and rejection of extra fields. |
| Web release build | Next.js compiled and type-checked the app, generated the home page and built the gateway and Google callback routes. |
| Local Compose | PostgreSQL 16, router, analytics and web started. The database reported healthy. Only the web port was published to the host. |
| Live integration suite | All three HTTP tests passed. Concurrent replays added zero rows. The seven-event projection had four priority decisions. A mismatched bearer, extra envelope fields and reads after revocation were rejected. |
| Delivery recovery | Stopped only analytics and requeued an existing synthetic event as a lost-acknowledgement test. One event remained pending, and retry history appeared. After restarting analytics, the queue drained and the aggregate stayed at seven. |
| Android build and unit tests | Gradle assembled the debug APK and all four JUnit tests passed on JDK 17. The release-signing path was not exercised. |
| Native routing and worker | Installed the APK on the emulator and observed four priority demo signals. Enabled local capture and Android notification access on that test device. Two identical job notifications and a synthetic OTP yielded exactly one device row in SQLite, categorized as jobs. A manual WorkManager run recorded completion. |
| Browser interaction | Exercised Home, Alerts, Mail, Analytics and Settings in headless Chrome. Priority and SMS filters worked, the two-message SMS conversation expanded, and replay reported seven duplicates. The 390-pixel layout had no horizontal overflow. |
| Paired device sync | Created a private test pairing in the browser and transferred it to the emulator over a loopback USB-style port bridge. Android wrapped the pairing with its Keystore and sent encrypted counts. The browser decrypted one jobs signal and revoked the pairing. |
| Google | Both clients built with identity and read-only Gmail consent implemented. Credentials were unset. The disconnected web API and UI were exercised. Provider sign-in, live Gmail counts and provider revocation require an authorized test account and remain unverified. |

The background worker was run manually during verification. A full 30-minute scheduler cycle, OEM-specific background restrictions, real carrier SMS, banking notifications and Android versions other than API 34 remain untested. The deterministic rules are a first classifier. The fixture counts do not establish real-world classification accuracy.
