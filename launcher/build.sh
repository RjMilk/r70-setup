#!/usr/bin/env bash
# Builds launcher.apk without Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner.
# Builds in an ASCII temp folder (SDK tools dislike Cyrillic paths), then copies the APK back.
set -euo pipefail
export MSYS_NO_PATHCONV=1

SRC="$(cd "$(dirname "$0")" && pwd)"
SDK="${LOCALAPPDATA}/Android/Sdk"
BT="$SDK/build-tools/36.0.0"
JAR="$SDK/platforms/android-37.0/android.jar"
JBR="/c/Program Files/Android/Android Studio/jbr/bin"
OUT="${TEMP:-/tmp}/r70-launcher-build"
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
export PATH="$JBR:$PATH"

rm -rf "$OUT"; mkdir -p "$OUT"
cp -r "$SRC/res" "$SRC/src" "$SRC/AndroidManifest.xml" "$OUT/"
cd "$OUT"

"$BT/aapt2.exe" compile --dir res -o res.zip
mkdir -p gen classes
"$BT/aapt2.exe" link -o base.apk -I "$JAR" --manifest AndroidManifest.xml --java gen res.zip --auto-add-overlay

"$JBR/javac.exe" --release 17 -encoding UTF-8 -nowarn -cp "$JAR" -d classes \
  $(find src gen -name '*.java')

"$BT/d8.bat" --release --min-api 29 --lib "$JAR" --output . $(find classes -name '*.class')

cp base.apk unsigned.apk
"$JBR/jar.exe" -uf unsigned.apk classes.dex 2>/dev/null || zip -q unsigned.apk classes.dex
"$BT/zipalign.exe" -f -p 4 unsigned.apk aligned.apk
"$BT/apksigner.bat" sign --ks "$USERPROFILE/.android/debug.keystore" --ks-pass pass:android \
  --key-pass pass:android --ks-key-alias androiddebugkey --out launcher.apk aligned.apk

cp launcher.apk "$SRC/launcher.apk"
ls -la "$SRC/launcher.apk"
