#!/usr/bin/env bash
# Builds tcl-earc-fix.apk without Gradle: aapt2 + javac + d8 + apksigner.
# Needs JDK 17+ and the Android SDK with build-tools;34.0.0 and platforms;android-34.
#   ANDROID_HOME  Android SDK path (required)
#   D8_JAR        optional: path to an r8.jar (>= 8.5) to use instead of build-tools' d8
#                 (the d8 in build-tools 34 crashes on classes compiled by JDK 21)
#   KEYSTORE      signing keystore (default ./release.jks, created if missing; keep it private)
#   KS_PASS       keystore password (default: android)
set -euo pipefail
: "${ANDROID_HOME:?set ANDROID_HOME to your Android SDK}"
BT="$ANDROID_HOME/build-tools/34.0.0"; AJ="$ANDROID_HOME/platforms/android-34/android.jar"
KEYSTORE="${KEYSTORE:-release.jks}"; KS_PASS="${KS_PASS:-android}"
cd "$(dirname "$0")"; rm -rf out; mkdir -p out/classes out/dex out/res out/gen
"$BT/aapt2" compile --dir app/res -o out/res/res.zip
"$BT/aapt2" link -o out/base.apk -I "$AJ" --manifest app/AndroidManifest.xml \
  --min-sdk-version 29 --target-sdk-version 35 --java out/gen --custom-package com.earcfix.realtek out/res/res.zip
javac --release 11 -classpath "$AJ" -d out/classes $(find app/src out/gen -name '*.java')
if [ -n "${D8_JAR:-}" ]; then
  java -cp "$D8_JAR" com.android.tools.r8.D8 --lib "$AJ" --min-api 29 --output out/dex $(find out/classes -name '*.class')
else
  "$BT/d8" --lib "$AJ" --min-api 29 --output out/dex $(find out/classes -name '*.class')
fi
cp out/base.apk out/unsigned.apk
python3 -c "import zipfile;zipfile.ZipFile('out/unsigned.apk','a').write('out/dex/classes.dex','classes.dex')"
"$BT/zipalign" -f 4 out/unsigned.apk out/aligned.apk
[ -f "$KEYSTORE" ] || keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KS_PASS" -keypass "$KS_PASS" -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname CN=tcl-earc-fix >/dev/null
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$KS_PASS" --out tcl-earc-fix.apk out/aligned.apk
echo "built $(pwd)/tcl-earc-fix.apk"
