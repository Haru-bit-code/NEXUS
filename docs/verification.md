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

## Not verified

- Upgrading the existing `nexus-local` Compose project and its database volume in place. The prior-schema test covers the table layout only.
- Android 8.0 was not run. The API 26 fix is confirmed by lint only. No Android version other than 14 was exercised.
- Google sign-in, live Gmail counts and revocation need an authorized test account.
- A full 30-minute scheduler cycle, OEM background limits, real carrier SMS and banking notifications.
- Classifier accuracy on real messages. Training data and fixtures are synthetic.
