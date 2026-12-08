# Running NEXUS for your group

This sets up a self-hosted server for a small invited group (5–10 people) and a signed Android app. Nothing here has been deployed; each step that needs your accounts, domain or keys is yours to run.

## 1. Google project

1. In [Google Cloud console](https://console.cloud.google.com/), create a project and enable the **Gmail API**.
2. Configure the OAuth consent screen as **External**, add the scope `gmail.readonly`, and add each person as a **test user**.
3. Create a **Web application** client. Add the redirect URI `https://YOUR-DOMAIN/api/google/callback`. Keep its client ID and secret.
4. After step 3 below, create an **Android** client with package `dev.nexus.hub` and your release certificate SHA-1.

`gmail.readonly` is a restricted scope. While the project is in **Testing**, only listed test users can connect and Google expires their consent after 7 days. Publishing it to everyone needs Google's verification, including a security assessment, and a privacy policy you have reviewed (a draft is served at `/privacy`).

## 2. Server

You need a Linux host with Docker, a domain pointing at it, and ports 80 and 443 open.

```sh
python3 scripts/prod_env.py          # writes .env.production with random secrets
# fill in NEXUS_DOMAIN, NEXUS_ALLOWED_EMAILS (comma separated), GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET
docker compose --env-file .env.production -f compose.prod.yaml up --build -d --wait
curl https://YOUR-DOMAIN/api/health
```

Caddy obtains the HTTPS certificate. Only Caddy is published. Sign-in is required, only the listed addresses get in, and the server refuses all data if sign-in is not fully configured. To remove someone, delete their address and run the `up` command again.

- **Backups:** `scripts/backup.sh` writes a database dump to `backups/`. Schedule it and copy the files off the host. Keep `.env.production` backed up separately.
- **Updates:** pull the new code and run the `up` command again.
- **Logs:** `docker compose --env-file .env.production -f compose.prod.yaml logs web api edge`.

## 3. Android app

Create your signing key once and keep the file and password safe. Losing either means people must uninstall to get updates.

```sh
keytool -genkeypair -v -keystore ~/nexus-release.jks -alias nexus -keyalg RSA -keysize 4096 -validity 10000
```

```sh
read -rs NEXUS_KEYSTORE_PASSWORD && export NEXUS_KEYSTORE_PASSWORD
NEXUS_KEYSTORE=~/nexus-release.jks NEXUS_GOOGLE_WEB_CLIENT_ID=YOUR-WEB-CLIENT-ID scripts/release_apk.sh
```

A release build cannot be installed over an earlier debug build. Uninstalling the debug app erases its on-phone inbox, learned priorities and settings.

Phones that install the APK from a file may still be warned or blocked by Play Protect because the app reads notifications. Distributing through a Play Console testing track avoids sideloading, but needs a developer account, a higher target SDK than the current 34 and Google's review of notification access.

## What this setup does not include

- Sending or composing mail: access is read-only.
- Acting as the default SMS app.
- Per-person data on the server: signed-in people share the sample inbox and sample analytics. Their Gmail view and phone pairing are private to their own browser session.
- Monitoring or alerting beyond container health checks.
- An independent security review.
