#!/bin/bash
set -euo pipefail
apk=${1:-release/Aatmn.apk}
tools=${BUILD_TOOLS:-"$ANDROID_HOME/build-tools/35.0.0"}
fingerprint=0e5c7091f884af4b05de43f80ca2de63c6374fe742236b9bfa617d27cc8a5532
certs=$("$tools/apksigner" verify --min-sdk-version 22 --max-sdk-version 22 --print-certs "$apk")
actual=$(awk '/certificate SHA-256 digest:/ {print $NF}' <<< "$certs")
if [[ "$actual" != "$fingerprint" ]]; then
    echo "This APK needs the original Jarvis Desk signing key to install as an update." >&2
    exit 1
fi
"$tools/zipalign" -c 4 "$apk"
if [[ "${2:-}" != --native-only ]]; then
    unzip -p "$apk" assets/Aatmn.html | cmp - Aatmn.html
    unzip -p "$apk" assets/clipboard.html | cmp - android/clipboard.html
fi
unzip -p "$apk" assets/isrgrootx1.pem | cmp - android/isrgrootx1.pem
unzip -p "$apk" assets/remote.html | cmp - android/remote.html
code=$("$tools/aapt2" dump badging "$apk" | awk -F"'" '/^package: / {print $4}')
[[ "$code" == "$(unzip -p "$apk" assets/native-code)" ]]
echo "Verified Android 5.1 signature, alignment and native version."
