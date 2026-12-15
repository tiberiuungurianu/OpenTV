#!/bin/bash
set -eu
cd "$(dirname "$0")"
B=${B:-$ANDROID_HOME/build-tools/34.0.0}
J=${J:-$ANDROID_HOME/platforms/android-24/android.jar}
R8=${R8:-$PWD/tools/r8.jar}
D=$(mktemp -d)
trap 'rm -rf "$D"' EXIT
mkdir -p "$D/classes" "$D/dex"
if [ -n "${ECJ:-}" ]; then
 java -jar "$ECJ" -1.8 -classpath "$J" -d "$D/classes" src/dev/opentvlab/home/*.java
else
 javac --release 8 -classpath "$J" -d "$D/classes" src/dev/opentvlab/home/*.java
fi
(cd "$D/classes" && jar cf "$D/app.jar" .)
# Homebrew build-tools d8 crashes on this project; use bundled R8 when present
if [ -f "$R8" ]; then
 java -cp "$R8" com.android.tools.r8.D8 --min-api 24 --lib "$J" --output "$D/dex" "$D/app.jar"
else
 "$B/d8" --min-api 24 --lib "$J" --output "$D/dex" "$D/app.jar"
fi
"$B/aapt" package -M AndroidManifest.xml -S res -I "$J" -F "$D/raw.apk"
(cd "$D/dex" && zip -q "$D/raw.apk" classes.dex)
"$B/zipalign" 4 "$D/raw.apk" "$D/aligned.apk"
"$B/apksigner" sign --ks "$KEYSTORE" --ks-pass env:KS_PASS --out OpenTVHome.apk "$D/aligned.apk"
"$B/apksigner" verify --verbose OpenTVHome.apk
"$B/aapt" dump permissions OpenTVHome.apk
"$B/aapt" dump badging OpenTVHome.apk | head -3
cp -f OpenTVHome.apk OpenTVHome-1.8-dev-v40.apk
