#!/usr/bin/env bash
# Builds Home.apk with only the Android SDK command-line tools (no Gradle, no libraries).
set -euo pipefail
cd "$(dirname "$0")"
# Works on macOS, Linux and Windows (inside WSL). Finds the Android SDK in the usual places.
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
for c in "$SDK" "$HOME/Library/Android/sdk" "$HOME/Android/Sdk" "$HOME/android-sdk" /opt/android-sdk /usr/lib/android-sdk; do
  [ -n "$c" ] && [ -d "$c/build-tools/35.0.0" ] && { SDK="$c"; break; }
done
BT="$SDK/build-tools/35.0.0"
JAR="$SDK/platforms/android-34/android.jar"
missing=""
[ -x "$BT/aapt2" ] || missing="$missing build-tools;35.0.0"
[ -f "$JAR" ] || missing="$missing platforms;android-34"
if [ -n "$missing" ]; then
  echo "Android SDK pieces missing:$missing"
  echo "Install them with: sdkmanager$missing   (then set ANDROID_HOME to the SDK folder)"
  exit 1
fi
for t in javac keytool zip; do command -v $t >/dev/null || { echo "Missing '$t'. Install Java 17 (JDK) and zip first."; exit 1; }; done
OUT=build
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml --java "$OUT/gen" \
  --min-sdk-version 26 --target-sdk-version 30 -o "$OUT/unsigned.apk" "$OUT/res.zip"

javac -source 11 -target 11 -nowarn -Xlint:-options -encoding UTF-8 \
  -classpath "$JAR" -d "$OUT/classes" $(find src "$OUT/gen" -name '*.java')

D8="$BT/d8"; [ -f "$BT/d8.bat" ] && D8="$BT/d8.bat"   # Windows ships .bat wrappers
"$D8" --min-api 26 --lib "$JAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
cp "$OUT/unsigned.apk" "$OUT/with-dex.apk"
(cd "$OUT/dex" && zip -q -j ../with-dex.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/with-dex.apk" "$OUT/aligned.apk"

KS="$HOME/.android/debug.keystore"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -storepass android -keypass android -alias androiddebugkey \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null
fi
APKSIGNER="$BT/apksigner"; [ -f "$BT/apksigner.bat" ] && APKSIGNER="$BT/apksigner.bat"
"$APKSIGNER" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/Home.apk" "$OUT/aligned.apk"
ls -la "$OUT/Home.apk"
