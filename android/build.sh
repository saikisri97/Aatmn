#!/bin/bash
# Run from any directory with JDK 17, Android SDK Platform 22 and Build Tools 35.
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ -x build/toolchain/jdk/bin/javac ]]; then
    export JAVA_HOME=${JAVA_HOME:-"$PWD/build/toolchain/jdk"}
    export ANDROID_HOME=${ANDROID_HOME:-"$PWD/build/toolchain"}
fi
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
sdk=${ANDROID_HOME:-"$HOME/Library/Android/sdk"}
platform=${ANDROID_JAR:-"$sdk/platforms/android-22/android.jar"}
tools=${BUILD_TOOLS:-"$sdk/build-tools/35.0.0"}
if [[ ! -r "$platform" || ! -x "$tools/aapt2" ]]; then
    echo "Set ANDROID_JAR and BUILD_TOOLS to the platform jar and Android build tools directory." >&2
    exit 1
fi

mkdir -p build
work=$(mktemp -d "$PWD/build/jarvis.XXXXXX")
trap 'rm -rf "$work"' EXIT
mkdir "$work/classes" "$work/dex" "$work/assets"
cp Jarvis.html "$work/assets/"
cp android/clipboard.html "$work/assets/"
"$tools/aapt2" compile --dir android/res -o "$work/resources.zip"
"$tools/aapt2" link -I "$platform" --manifest android/AndroidManifest.xml \
    -A "$work/assets" -o "$work/app.apk" "$work/resources.zip"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$platform" \
    -d "$work/classes" android/*.java
"$tools/d8" --min-api 22 --lib "$platform" --output "$work/dex" "$work/classes"/local/jarvis/desk/*.class
zip -qj "$work/app.apk" "$work/dex/classes.dex"
"$tools/zipalign" -f 4 "$work/app.apk" "$work/aligned.apk"

# Use the same private signing identity for subsequent, in-place updates.
umask 077
keys="$PWD/.jarvis-signing"
if [[ ! -d "$keys" ]]; then
    mkdir "$keys"
    openssl rand -hex 32 > "$keys/password"
    keytool -genkeypair -keystore "$keys/desk.p12" -storetype PKCS12 \
        -storepass:file "$keys/password" -keypass:file "$keys/password" \
        -alias desk -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Jarvis Desk"
fi
"$tools/apksigner" sign --ks "$keys/desk.p12" --ks-pass "file:$keys/password" \
    --v1-signing-enabled true --v4-signing-enabled false \
    --out "$work/signed.apk" "$work/aligned.apk"
"$tools/apksigner" verify --verbose --min-sdk-version 22 "$work/signed.apk"
mv "$work/signed.apk" build/Jarvis-OS.apk
echo "Built build/Jarvis-OS.apk"
if [[ "${1:-}" == "--release" ]]; then
    BUILD_TOOLS="$tools" bash android/check-apk.sh build/Jarvis-OS.apk
    mkdir -p release
    cp build/Jarvis-OS.apk release/Jarvis-OS.apk
    echo "Signed release ready to commit."
fi
