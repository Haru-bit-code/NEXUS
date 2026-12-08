# NEXUS task list · 5 December 2026

## To do, in order

| # | Task | Who |
| --- | --- | --- |
| 1 | Set other apps to **Silent**, not off. NEXUS cannot see a notification Android never shows. | You |
| 2 | In **Settings → Permissions**, choose what NEXUS alerts you about: **Important**, **Important + work** or **Everything**, then tap **Send test alert**. | You |
| 3 | Use it for a day. Note anything important that did not alert, and any spam that did. Check calls and alarms still sound before relying on it. | You |
| 4 | Check battery use; then lighten the moving background if it is high. | You, then Claude |
| 5 | Commit the work to git. Nothing since the first commit is saved in history. | You approve, Claude does |
| 6 | Create the Google project and sign-in credentials ([steps](production.md)). Rebuild and test Gmail on a phone with Google Play services (the test phone has none). | You, then Claude |
| 7 | Get a server and domain and start the production setup. Test a backup restore. | You, with Claude |
| 8 | Create your release signing key and build the release app. Moving to it requires uninstalling the debug app, which erases its data. | You, then Claude |
| 9 | Share with the other 5–10 people. Decide between sending the file (Play Protect may block it) and a Play Console testing track. | You |
| 10 | Independent security review before wider use. | Someone else |

## Completed

- Android app: notification capture, one-time-code exclusion, per-person priorities, learned sender list, notification router.
- Android and web redesign in the dark liquid-glass style.
- Priority scoring fixes from tests with mock apps (600 notifications and a 400-message mailbox on an emulator).
- NEXUS alerts (0.7): selectable level, calls and alarms included, sign-in code notice, test button.
- Google sign-in with an allow list, and a read-only Gmail list on web and Android (not yet tried with a real Google account).
- Production setup files: HTTPS stack, backup script, release signing, setup guide (nothing deployed).
- 0.7 installed on your phone with its data kept.

## Not built

Sending or composing mail, acting as the default SMS app, and separate data per person on the server.
