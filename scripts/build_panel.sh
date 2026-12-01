#!/usr/bin/env bash
# Build the Metridium Control Panel APK with the raw SDK toolchain (no Gradle/AGP):
# aapt2 compile+link -> javac -> d8 -> dex into APK -> zipalign -> apksigner.
#
# Needs: ANDROID_HOME (SDK 35: platforms;android-35 + build-tools;35.0.0) and a JDK
# (javac) on PATH or in $JDK. The signing keystore is generated on first run.
set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK="${ANDROID_HOME:?set ANDROID_HOME to the Android SDK}"
BT="$SDK/build-tools/35.0.0"
AJ="$SDK/platforms/android-35/android.jar"
JDK="${JDK:-}"
JAVAC="${JAVAC:-$JDK/bin/javac}"
JAVA_BIN="${JAVA_BIN:-$JDK/bin/java}"

B="$DIR/panel/build"
KS="${METRIDIUM_PANEL_KEYSTORE:-$DIR/panel/metridium-panel.keystore}"
KS_PASS="${METRIDIUM_PANEL_KEYSTORE_PASS:-metridium}"

rm -rf "$B"; mkdir -p "$B/gen" "$B/classes" "$B/dex"

echo "[1/6] aapt2 compile resources..."
"$BT/aapt2" compile --dir "$DIR/panel/res" -o "$B/res.zip"

echo "[2/6] aapt2 link..."
"$BT/aapt2" link -o "$B/base.apk" -I "$AJ" \
  --manifest "$DIR/panel/AndroidManifest.xml" \
  --java "$B/gen" "$B/res.zip"

echo "[3/6] javac..."
find "$DIR/panel/src" "$B/gen" -name '*.java' > "$B/sources"
"$JAVAC" -encoding UTF-8 -source 11 -target 11 -nowarn -classpath "$AJ" \
  -d "$B/classes" @"$B/sources"

echo "[4/6] d8..."
find "$B/classes" -name '*.class' > "$B/classes.list"
"$BT/d8" --release --lib "$AJ" --min-api 26 --output "$B/dex" @"$B/classes.list"

echo "[5/6] package..."
cp "$B/base.apk" "$B/unsigned.apk"
(cd "$B/dex" && zip -q -u "$B/unsigned.apk" classes.dex)
"$BT/zipalign" -f 4 "$B/unsigned.apk" "$B/aligned.apk"

echo "[6/6] sign..."
if [ ! -f "$KS" ]; then
  "$JAVAC" -version >/dev/null 2>&1 || true
  "$(dirname "$JAVAC")/keytool" -genkeypair -v -keystore "$KS" -storetype PKCS12 \
    -alias metridium -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KS_PASS" -keypass "$KS_PASS" \
    -dname "CN=Metridium Panel, OU=Metridium, O=Metridium, L=Internet, C=XX" > /dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-key-alias metridium --ks-pass "pass:$KS_PASS" \
  --out "$B/MetridiumControlPanel.apk" "$B/aligned.apk"
"$BT/apksigner" verify --print-certs "$B/MetridiumControlPanel.apk" | head -4

echo "OK: $B/MetridiumControlPanel.apk"
