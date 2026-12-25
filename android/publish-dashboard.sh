#!/bin/bash
# Can also be installed as this checkout's pre-commit hook.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
mode=${1:-sign}
if [[ "$mode" == sign ]]; then
    if git diff --cached --quiet -- Aatmn.html android/clipboard.html release/Aatmn.apk; then exit 0; fi
    if ! git diff --quiet -- release/Aatmn.update; then
        echo "Unstaged update file. Preserve your changes before publishing." >&2
        exit 1
    fi
fi
if [[ -x build/toolchain/jdk/bin/javac ]]; then
    export PATH="$PWD/build/toolchain/jdk/bin:$PATH"
fi
mkdir -p build
work=$(mktemp -d "$PWD/build/publish.XXXXXX")
trap 'rm -rf "$work"' EXIT
javac -encoding UTF-8 -d "$work" android/UpdateBundle.java android/UpdateSource.java android/tools/*.java
if [[ "$mode" == verify || "$mode" == live ]]; then
    java -cp "$work" local.jarvis.desk.Publish verify .
    java -ea -Dhttps.protocols=TLSv1.2 -cp "$work" local.jarvis.desk.UpdateTest "$mode"
    exit 0
fi
[[ "$mode" == sign ]]
# Read only the index, including partial commits. Never ship unstaged edits.
mkdir "$work/android" "$work/release"
for path in Aatmn.html android/clipboard.html android/AndroidManifest.xml release/Aatmn.apk; do
    git show ":$path" > "$work/$path"
done
if git cat-file -e HEAD:release/Aatmn.update 2>/dev/null; then
    git show HEAD:release/Aatmn.update > "$work/release/Aatmn.update"
fi
java -cp "$work" local.jarvis.desk.Publish sign "$work"
mv "$work/release/Aatmn.update" release/Aatmn.update
git add -- release/Aatmn.update
