# ADR 002 · Observe on-device and preserve original alerts

Accepted for the local slice on 4 December 2026.

Notification access is a user-controlled Android setting. NEXUS observes eligible notifications after posting. The application also has its own capture switch. Both gates must be open for a device record to be created. Android and source applications determine which details are available. System notifications and redacted content can be unavailable. Design source: [NotificationListenerService](https://developer.android.com/reference/android/service/notification/NotificationListenerService).

The listener skips its own package, OS-secret notifications, platform group summaries, empty content and common OTP/code patterns. Matching runs in memory. Device rows contain a keyed identifier, a keyed thread identifier, generic display text, channel, category, score and time. Android Keystore holds the HMAC key. A five-minute time bucket suppresses an identical repost from the same notification key while allowing changed content through. The fallback thread identity uses the originating package and title when the app supplies no conversation shortcut. It is approximate.

Both platforms load the same ordered rules and seven synthetic examples. The December 5 update adds an offline statistical fallback using Python-exported weights. Rule hits keep their existing scores. Scores 80–100 enter priority, 50–79 enter grouped, and lower scores enter quiet. Calls, alarms and error-category events receive a critical override. An optional mirror posts a generic private NEXUS notification for noncritical priority events. It is off initially. Originals remain visible through classifier errors, permission loss or storage failures. Critical alerts retain their original delivery. Protected codes are excluded even when a category would otherwise be urgent.

WorkManager schedules a unique periodic review, initially 30 minutes. Settings offers 15, 30 or 60 minutes and a manual run. Reviews prune seven-day-old device rows, record outcomes, and publish category counts only while paired. Android controls actual execution time. See [periodic work](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work).

Mock SMS examples support expandable conversations. Device SMS items come from observable notifications from the default SMS package. Full SMS/MMS history, composing and delivery would require a dedicated implementation. The manifest requests neither the SMS role nor SMS read/send permissions.
