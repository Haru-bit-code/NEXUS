# ADR 002 · Observe on-device and preserve original alerts

Accepted for the local slice on 4 December 2026.

Notification access is a user-controlled Android setting. NEXUS observes eligible notifications after posting. The application also has its own capture switch. Both gates must be open for a device record to be created. Android and source applications determine which details are available. System notifications and redacted content can be unavailable. Design source: [NotificationListenerService](https://developer.android.com/reference/android/service/notification/NotificationListenerService).

The listener skips its own package, OS-secret notifications, platform group summaries, empty content and common OTP/code patterns. Matching runs in memory. Device rows contain a keyed identifier, a keyed thread identifier, generic display text, channel, category, score and time. Android Keystore holds the HMAC key. A five-minute time bucket suppresses an identical repost from the same notification key while allowing changed content through. The fallback thread identity uses the originating package and title when the app supplies no conversation shortcut. It is approximate.

Both platforms load the same ordered rules and seven synthetic examples. The December 5 update adds an offline statistical fallback using Python-exported weights. Rule hits keep their existing scores. Scores 80–100 enter priority, 50–79 enter grouped, and lower scores enter quiet. Calls, alarms and error-category events receive a critical override. An optional mirror posts a generic private NEXUS notification for noncritical priority events. It is off initially. Originals remain visible through classifier errors, permission loss or storage failures. Critical alerts retain their original delivery. Protected codes are excluded even when a category would otherwise be urgent.

WorkManager schedules a unique periodic review, initially 30 minutes. Settings offers 15, 30 or 60 minutes and a manual run. Reviews prune seven-day-old device rows, record outcomes, and publish category counts only while paired. Android controls actual execution time. See [periodic work](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work).

Mock SMS examples support expandable conversations. Device SMS items come from observable notifications from the default SMS package. Full SMS/MMS history, composing and delivery would require a dedicated implementation. The manifest requests neither the SMS role nor SMS read/send permissions.

## Update · Per-person priorities and optional content (version 0.2)

This replaces the earlier statements about generic labels and code patterns where they differ.

Device rows now name the originating app. A separate switch, off by default, also stores the sender or title and up to 300 characters of text on the phone for seven days. Turning it off clears stored text. None of it enters paired snapshots, which remain category totals.

Notifications with one-time-code wording or a split-digit shape are skipped. Weaker words such as code, PIN, verify or sign-in cause a skip only next to a number of three or more digits. Other notifications containing numbers are kept, and runs of four or more digits are masked in stored text. This is a pattern filter: codes in other languages or unusual wording can be classified, and may be stored unmasked if they contain letters or short digit groups.

Each phone holds its own priority profile: a High, Normal or Low choice per category and per app, plus always-priority and keep-quiet words. Precedence is critical override, priority words, quiet words, app choice, category choice, then the shared rules and model. Choices apply to notifications captured afterward. Originals are never altered.

On connection, and when capture is switched on, the listener also reads notifications already in the shade. Ongoing noncritical notifications are skipped. The selected inbox source persists across restarts.

## Update · Learned priority memory (version 0.3)

A separate switch, off by default, builds a per-sender memory on the phone using counting rules. Messages and mail are remembered by sender or conversation name, other alerts by app. Each entry holds the name, source, number seen, opened and swiped away, the strongest rule score with its category, and the last time. No message text is stored, one-time codes are never counted, long numbers are masked and phone numbers are reduced to their last four digits. Entries unused for 90 days are pruned and can be cleared at once. The memory is never synced.

A sender becomes High after at least three reactions of which three quarters are opens, and Low after at least five of which at most one fifth are opens. Volume alone changes nothing. Android reports a tap on an alert or an individual swipe; reading inside the source app and clearing everything are ignored. High raises new alerts to 85. Low caps alerts below the priority threshold at 40. Alerts the rules already score 80 or more, calls, alarms and security alerts are not lowered. Explicit choices and words override the memory. Entries sharing a normalized name merge across sources, so two different people with the same name share one entry.

When Gmail read access is granted and learning is on, the app reads sender, subject and labels of up to 200 messages from the last 90 days. Subjects are scored in memory and discarded. Read and starred mail counts as interest, promotions and mail unread for two days count against. Each scan replaces the previous mail result.

Android offers no notification history, so learning starts from the alerts currently in the shade.

## Update · Advert and urgency wording (version 0.4)

This replaces the 0.3 statements about which alerts habits may lower and how the list is ranked.

A shared `signals.json` holds three whole-word lists used by Android and the backend. Advert wording caps a score at 40. Urgent wording raises it to at least 90. Protected wording (security, debits, salary, failed or due payments, interview invitations, incidents, review requests) is never treated as an advert. Learned Low now caps any alert at 40, including ones the keyword rules rank as priority, except calls, alarms, protected wording and urgent wording without advert wording. A sender is ranked by its typical rule score, so a single strong alert no longer carries a noisy sender. Hindi code wording next to digits is skipped.

The lists are English apart from that code pattern. Unlisted phrasing falls back to the earlier rules.
