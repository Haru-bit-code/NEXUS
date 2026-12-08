#!/bin/sh
# Builds the signed release APK. Needs NEXUS_KEYSTORE and NEXUS_KEYSTORE_PASSWORD in the environment,
# and optionally NEXUS_GOOGLE_WEB_CLIENT_ID to turn on Google sign-in.
set -eu
: "${NEXUS_KEYSTORE:?path to your release keystore}"
: "${NEXUS_KEYSTORE_PASSWORD:?keystore password}"
cd "$(dirname "$0")/../android"
./gradlew :app:testDebugUnitTest :app:assembleRelease "-PnexusGoogleWebClientId=${NEXUS_GOOGLE_WEB_CLIENT_ID:-}"
mkdir -p ../dist
cp app/build/outputs/apk/release/app-release.apk ../dist/NEXUS-release.apk
echo "dist/NEXUS-release.apk"
echo "Certificate fingerprint for the Google Android client:"
keytool -list -v -keystore "$NEXUS_KEYSTORE" -alias "${NEXUS_KEY_ALIAS:-nexus}" -storepass:env NEXUS_KEYSTORE_PASSWORD | grep SHA1
