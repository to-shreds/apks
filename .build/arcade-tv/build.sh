#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:?Android SDK required}"
bt="$sdk/build-tools/35.0.0"
jar="$sdk/platforms/android-35/android.jar"
mkdir -p build/classes build/test build/dex
javac -d build/test src/app/familyarcade/tv/PadState.java tests/app/familyarcade/tv/PadStateTest.java
java -cp build/test app.familyarcade.tv.PadStateTest
"$bt/aapt2" compile --dir res -o build/resources.zip
"$bt/aapt2" link -I "$jar" --manifest AndroidManifest.xml -o build/unsigned.apk build/resources.zip
javac -source 8 -target 8 -classpath "$jar" -d build/classes $(find src -name '*.java')
"$bt/d8" --min-api 23 --lib "$jar" --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$bt/zipalign" -f 4 build/unsigned.apk build/aligned.apk
