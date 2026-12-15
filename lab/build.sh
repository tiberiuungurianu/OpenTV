#!/bin/bash
set -eu
cd "$(dirname "$0")"
B=${B:-$ANDROID_HOME/build-tools/34.0.0}
J=${J:-$ANDROID_HOME/platforms/android-24/android.jar}
D=$(mktemp -d)
trap 'rm -rf "$D"' EXIT
mkdir "$D/classes"
if [ -n "${ECJ:-}" ]; then
 java -jar "$ECJ" -1.8 -classpath "$J" -d "$D/classes" src/dev/opentvlab/manager/Main.java
else
 javac --release 8 -classpath "$J" -d "$D/classes" src/dev/opentvlab/manager/Main.java
fi
"$B/d8" --min-api 24 --lib "$J" --output "$D" "$D"/classes/dev/opentvlab/manager/*.class
"$B/aapt" package -M AndroidManifest.xml -I "$J" -F "$D/raw.apk"
(cd "$D" && zip -q raw.apk classes.dex)
"$B/zipalign" 4 "$D/raw.apk" "$D/aligned.apk"
"$B/apksigner" sign --ks "$KEYSTORE" --ks-pass env:KS_PASS --out OpenTVLab.apk "$D/aligned.apk"
"$B/apksigner" verify --verbose OpenTVLab.apk
"$B/aapt" dump permissions OpenTVLab.apk
