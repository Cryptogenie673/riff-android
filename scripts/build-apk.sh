#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Android SDK is required}}"
TOOLS="$SDK/build-tools/35.0.1"
ANDROID="$SDK/platforms/android-35/android.jar"
test -f "$ANDROID"
test -x "$TOOLS/aapt2"
rm -rf build
mkdir -p build/generated build/classes build/dex
"$TOOLS/aapt2" compile --dir app/src/main/res -o build/compiled.zip
"$TOOLS/aapt2" link -I "$ANDROID" --manifest app/src/main/AndroidManifest.xml --java build/generated -A app/src/main/assets --min-sdk-version 23 --target-sdk-version 34 -o build/unsigned.apk build/compiled.zip
find app/src/main/java build/generated -name '*.java' > build/sources.txt
javac -source 8 -target 8 -encoding UTF-8 -classpath "$ANDROID" -d build/classes @build/sources.txt
jar cf build/classes.jar -C build/classes .
"$TOOLS/d8" --min-api 23 --lib "$ANDROID" --output build/dex build/classes.jar
zip -j -q build/unsigned.apk build/dex/classes.dex
"$TOOLS/zipalign" -p -f 4 build/unsigned.apk build/aligned.apk
# One-time test signing key; it is never committed or uploaded.
keytool -genkeypair -keystore build/test-signing.jks -storetype JKS -storepass changeit -keypass changeit -alias riff -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Riff Android Test Build' -noprompt
"$TOOLS/apksigner" sign --ks build/test-signing.jks --ks-key-alias riff --ks-pass pass:changeit --key-pass pass:changeit --out build/Riff.apk build/aligned.apk
"$TOOLS/apksigner" verify --verbose --print-certs build/Riff.apk
"$TOOLS/zipalign" -c -v 4 build/Riff.apk
"$TOOLS/aapt2" dump badging build/Riff.apk | tee build/badging.txt
grep -F "package: name='com.getriff.app'" build/badging.txt
grep -F "application-label:'Riff'" build/badging.txt
grep -F "launchable-activity: name='com.getriff.app.MainActivity'" build/badging.txt
sha256sum build/Riff.apk > build/Riff.apk.sha256
ls -lh build/Riff.apk
