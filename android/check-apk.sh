#!/bin/bash
set -euo pipefail
apk=${1:-release/Jarvis-OS.apk}
tools=${BUILD_TOOLS:-"$ANDROID_HOME/build-tools/35.0.0"}
fingerprint=0e5c7091f884af4b05de43f80ca2de63c6374fe742236b9bfa617d27cc8a5532
certs=$("$tools/apksigner" verify --min-sdk-version 22 --max-sdk-version 22 --print-certs "$apk")
actual=$(awk '/certificate SHA-256 digest:/ {print $NF}' <<< "$certs")
if [[ "$actual" != "$fingerprint" ]]; then
    echo "This APK needs the original Jarvis Desk signing key to install as an update." >&2
    exit 1
fi
"$tools/zipalign" -c 4 "$apk"
unzip -p "$apk" assets/Jarvis.html | cmp - Jarvis.html
unzip -p "$apk" assets/clipboard.html | cmp - android/clipboard.html
echo "Verified Android 5.1 signature, alignment and bundled pages."
