# Local verification

Tested on 5 December 2026 with synthetic inputs, after the FastAPI migration. The Android target was a disposable API 34 ARM64 emulator. The laptop stack ran natively with SQLite on loopback ports 4310 and 4101. The earlier NestJS record is kept in [verification-2026-12-04.md](verification-2026-12-04.md).

| Check | Observed result |
| --- | --- |
| Backend tests | All 8 passed, including the prior-schema PostgreSQL 16 test against an empty disposable database. |
| Model artifact and Python lint | `ai/train.py --check` reported no drift. Ruff 0.14.5 passed and the sources were formatted. |
| Web | Production build succeeded, TypeScript type check passed, and `npm audit --omit=dev` reported 0 vulnerabilities. |
| Live integration suite | All 3 HTTP tests passed against the native stack. |
| Android build | Clean debug build on JDK 17. All 5 JUnit tests passed. Android lint reported 0 errors and 9 warnings (dependency versions and pre-Android 12 backup rules). |
| Upgrade and offline use | Installing over the previous APK kept the existing SQLite rows. With Wi-Fi and mobile data off, Home showed 4 priority demo signals. |
| Capture | The listener access label followed the system grant. A repeated job notification produced one `jobs` row scored 55. A plain code and a split code (`482 913`) were not stored. No app crash was logged. |
| Worker | A new manual review ran while an earlier failed sync was waiting in retry backoff. |
| Paired sync | The browser decrypted the emulator's category totals through the FastAPI relay, then revoked the pairing. |
| Docker Compose | Built the API and web images and ran them with PostgreSQL 16 as a separate project on port 4321 with a new volume. All 3 integration tests passed before and after restarting the API and web containers. A requeued event was redelivered and the total stayed at seven. Only the web port was published, and both application containers ran as non-root users. The test containers, volume and built images were then removed. |
| Browser walkthrough | Priority and SMS filters, conversation expansion, Analytics, Mail, replay dedupe and the 390-pixel layout passed in headless Chrome. |

## Defects fixed in this pass

| Defect | Effect | Fix |
| --- | --- | --- |
| Settings called an API 27 method while `minSdk` is 26. | Opening Settings would crash on Android 8.0. | Uses `NotificationManagerCompat`. |
| Network security domains lacked `includeSubdomains`. | Android lint failed. | Set to `false`. |
| "Run review now" and the post-pairing sync used `KEEP`. | They were ignored while a failed sync waited in backoff. | Uses `REPLACE`. |
| Codes written as `482 913` or `482-913` passed the sensitive-content filter. | Such notifications were classified and recorded as metadata. | Filter extended, with unit tests. |
| `allowBackup="false"` alone does not cover device transfer on Android 12+. | App data could be copied to a new device. | Added data extraction rules that exclude it. |
| Two web error messages referred to the retired router service. | Misleading guidance. | They now name the local API. |

## Version 0.2 · capture and personal priorities

Clean build with all 9 JUnit tests passing and 0 lint errors. On the API 34 emulator, upgrading migrated the database from version 1 to 2 and kept the device rows. Enabling capture imported a notification already in the shade, including a payment amount that the old filter would have dropped. With content shown, a long account number was masked and a PIN notification was skipped. Choosing High for a category raised the next alert from 30 to 85. The phone inbox source survived a restart, turning content off cleared stored text, and no crash was logged. The emulator run did not cover manufacturer battery limits or third-party messaging apps.

## Version 0.2 on a physical phone

Samsung SM-M307F on Android 16, connected over USB, tested on 5 December 2026 with notifications posted from the adb shell. The product name (`infinity_m30s`) suggests a custom ROM, so stock Samsung behaviour is not covered.

| Check | Observed result |
| --- | --- |
| Install and capture | The APK installed over adb. Enabling capture imported a payment notification already in the shade. |
| Scoring | Interview invitation 92, candidate screening 55, invoice 85, ordinary message 30. A repeated invitation added no row. |
| One-time codes | PIN, split code, verification code and OTP wording were all skipped. |
| Content | A four-digit amount was masked. Turning content off cleared the stored text. |
| Priorities | Category High gave 85, app Low overrode it with 30, a priority word gave 95 and a quiet word gave 20. |
| Restart | After a force stop the phone inbox stayed selected, the listener reconnected and a new alert was captured. No NEXUS crash was logged. |

Three defects found in this run were fixed in 0.2.1:

| Defect | Fix | Checked |
| --- | --- | --- |
| "System access required" did not update after access was granted. | The line is re-read while Settings is open. | Emulator: revoke and grant with the page open. Phone: shows granted; access was not revoked there. |
| "Payment of 7500 received" was classed `other` and scored 30. | Added payment, debit and credit wording to the shared finance rule. | Unit test; 85 on emulator and phone. |
| "Skipped as codes" counted the same notifications again on each reconnect. | Each skipped post is remembered by a keyed hash of its system key and time, with no message text. | Unit test; no increase across two restarts on emulator and phone. |

For 0.2.1 all 11 Android unit tests passed, lint reported 0 errors and 9 warnings, and the backend tests passed with the PostgreSQL test skipped. Counts inflated by 0.2 are not reset.

Not covered: real third-party apps (none were captured), priority mirror alerts, the scheduled review and battery limits.

## Version 0.3 · learned priority list

All 17 Android unit tests passed and lint reported 0 errors and 9 warnings. On the API 34 emulator, with real text messages in the AOSP Messaging app:

| Check | Observed result |
| --- | --- |
| Upgrade | Database moved to version 3 and the saved profile was kept. |
| Opening | Three opened texts from one number made it High; Home listed it at 85. |
| Swiping | After five recorded swipes, a routine work text from that number scored 40 and an interview text stayed at 92. |
| Re-posts | The seen count did not rise on an app restart. |
| Stability | No NEXUS crash was logged. |

Not every swipe gesture was recorded: in the final run nine attempts produced five. The cause (gesture or Android's removal reason) was not isolated. The Gmail scan has unit tests for its scoring only; it has not run against a real account because no Google client ID is configured. Version 0.3 has not been run on a physical phone.

## Mock app load test

600 mock notifications from eight apps and a 400-message mock mailbox on the API 34 emulator, 5 December 2026. The truth labels and wording were written for this test with knowledge of the rules, including deliberate traps, so the figures show failure patterns and are not real-world accuracy.

| Measure | Result |
| --- | --- |
| Delivery | 548 stored, 52 skipped as codes, no other notification lost. |
| One-time codes | 52 of 53 skipped. A Hindi code notification was stored with its number masked. No code value was found in stored data. |
| Important reaching priority | 104 of 127. |
| Spam reaching priority | 72 of 197. |
| Normal reaching priority | 4 of 223. |
| Mail scan | Frequently read senders ranked High and ignored promotional senders Low. The reading behaviour was simulated. |
| Habits | Four opens raised a chat group from 30 to 85. Five of five swipes were recorded. An interview alert from the swiped app stayed at 92. The chosen advert already scored 30, so lowering was not shown in this run. |
| Stability | Cold start with the full inbox took 770 ms; no NEXUS crash or ANR was logged. |

Open findings:

- Keywords alone raise spam: "transaction", "interview", "invoice", "fraud" and "payment of" in adverts reach priority.
- Learned or scanned Low does not lower an alert the rules already score 80 or more, so that spam stays priority.
- Urgent personal wording, out-for-delivery and weather warnings scored 30.
- The priority list ranks a sender by its strongest alert ever, so one advert mentioning fraud put Mock News at 98.

## Version 0.4 · fixes for the mock test findings

All 22 Android unit tests passed, lint reported 0 errors and 9 warnings, and the backend tests passed with the PostgreSQL test skipped. The emulator database upgraded from version 3 to 4. The same mock load was repeated.

| Measure | Before | After |
| --- | --- | --- |
| Important reaching priority | 104 of 127 | 127 of 127 |
| Spam reaching priority | 72 of 197 | 23 of 197 |
| Normal reaching priority | 4 of 223 | 4 of 223 |
| Codes stored | 1 of 53 | 0 of 53 |

The wording lists were written with this data in view, so the table overstates real accuracy. A set of 25 other phrases in `holdout.json`, written before the lists by the same author, is a slightly fairer check:

| Unseen phrases reaching priority | Without the new lists | With them |
| --- | --- | --- |
| Spam (lower is better) | 6 of 10 | 1 of 10 |
| Important (higher is better) | 3 of 10 | 8 of 10 |
| Normal (lower is better) | 1 of 5 | 1 of 5 |

The 23 remaining spam items came from two senders that the later mail scan ranked Low. Afterwards a new alert from one of them scored 40 instead of 92. No NEXUS crash or ANR was logged. Version 0.4 has not been run on a physical phone.

## Version 0.5 · Android redesign

The Android screens were rebuilt to the supplied dark liquid-glass design. All unit tests passed and lint reported no errors. On the API 34 emulator, after the 600-notification mock load (scores identical to 0.4), the intro, Home, Alerts, Mail, Analytics, Settings, Notification router, Permissions and prioritization screens were captured and inspected. Cold start took 810 ms and no NEXUS crash or ANR was logged. Switching Mock News off in the router stored none of its next three alerts; switching it on stored all three. Screenshots used a temporary build without the secure-window flag, which was then restored.

Deliberate differences from the design: no default SMS setup, mail compose or Gmail message list, because those features do not exist; no system health or resource figures, because they are not measured; sender initials instead of brand logos; the system font instead of Inter; glass is drawn with translucency and no backdrop blur. The web client has not been redesigned. Version 0.5 has not been run on a physical phone.

## Web redesign

The laptop client was rebuilt to the supplied dark liquid-glass design. TypeScript type check and production build passed, and all 3 live HTTP tests passed. In the built-in browser: replay reported 7 duplicates; a pairing code was created, an encrypted snapshot uploaded by script was read and shown on Home, and the pairing was revoked; archiving and restoring a conversation and searching worked. Layouts were inspected at 1440, 900 and 375 px, with no horizontal overflow at 375 px. Chart colours passed the dark-surface palette check.

Deliberate differences from the design: figures come from the seven sample signals, so there is no comparison with yesterday, no time-range switch and no processing time; no mail compose or per-app routing controls, because the web client has no such features; system health lists four real checks and no percentage; no device name is invented. Not checked: a real phone paired with this build, Google sign-in, Safari or Firefox, a screen reader, and processor or battery cost of the animation.

## Production preparation · 0.6

Added required sign-in with an allow list, a read-only Gmail list on web and Android, security headers, a production Compose stack and release signing. 26 Android unit tests passed with 0 lint errors and 9 warnings; backend tests passed with the PostgreSQL test skipped; 5 web tests (classifier parity with Python, sign-in refusals, Gmail list against a stand-in Google) and 3 live tests passed. The production stack was built and started locally with throwaway values and a local certificate: health was OK, data answered 401 without a session, headers including HSTS were present, containers ran as non-root and a database dump succeeded; it was then removed. A release APK signed with the Android debug key was verified and launched on the API 34 emulator without a crash.

Not checked: real Google sign-in or Gmail on either client, a public domain and certificate, a restore from backup, the Android Gmail list on a device, the CI workflow on GitHub, load, and any independent security review.

## Notification alerts · 0.7

Reported: no NEXUS notification after other apps were silenced. On the phone, permission and the alert channel were allowed and a fake priority notification did produce an alert, so delivery worked; alerts were limited to scores of 80 or more, excluded calls and alarms, and one-time codes produced nothing. 0.7 adds a level choice, includes critical notifications, announces codes without reading them out and adds a test button. 27 unit tests passed, lint 0 errors and 9 warnings. On the phone with fake notifications at the default level: a priority one and a code one each alerted, an ordinary one did not, and no crash was logged. The other two levels, the test button, calls and alarms were not exercised on a device.

## Open in source app · 0.8

Double-tapping a message in NEXUS opens it in the app it came from. Build and unit tests passed, lint 0 errors and 9 warnings. On the API 34 emulator with a mock bank app: a double tap used the notification's own tap action; after the notification was cleared and NEXUS restarted, it opened the app through its launcher; a single tap still expanded the conversation; no crash was logged. Mock apps have one screen, so landing on an exact message in a real app was not checked. The Home and Gmail list double taps and a physical phone were not exercised.

## Not verified

- Upgrading the existing `nexus-local` Compose project and its database volume in place. The prior-schema test covers the table layout only.
- Android 8.0 was not run. The API 26 fix is confirmed by lint only. No Android version other than 14 was exercised.
- Google sign-in, live Gmail counts and revocation need an authorized test account.
- A full 30-minute scheduler cycle, OEM background limits, real carrier SMS and banking notifications.
- Classifier accuracy on real messages. Training data and fixtures are synthetic.
