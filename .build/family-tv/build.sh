#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:?Android SDK required}"
bt="$sdk/build-tools/35.0.0"
jar="$sdk/platforms/android-35/android.jar"
rm -rf build
mkdir -p build/classes build/dex build/out build/res/drawable
node --test tests/models.test.cjs
for js in assets/*.js; do node --check "$js"; done
javac -source 8 -target 8 -classpath "$jar" -d build/classes $(find src -name '*.java')
"$bt/d8" --min-api 23 --lib "$jar" --output build/dex $(find build/classes -name '*.class')
cat > build/res/drawable/banner.xml <<'XML'
<shape xmlns:android="http://schemas.android.com/apk/res/android"><solid android:color="#176c70"/><size android:width="320dp" android:height="180dp"/><corners android:radius="12dp"/></shape>
XML
"$bt/aapt2" compile --dir build/res -o build/resources.zip
for mode in party science; do
  if [[ "$mode" = party ]]; then label="Family Party Hub"; stem="Family-Party-Hub"; else label="Science Simulator"; stem="Science-Simulator"; fi
  mkdir -p "build/$mode/assets"
  cp assets/shared.css assets/shared.js assets/models.js "build/$mode/assets/"
  if [[ "$mode" = party ]]; then cp assets/party.html assets/party.js assets/phone.html assets/phone.js assets/qrcode.min.js assets/LICENSE.qrcode-generator.txt "build/$mode/assets/"; else cp assets/science.html assets/science.js "build/$mode/assets/"; fi
  cat > "build/$mode/AndroidManifest.xml" <<XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="app.familytv.$mode" android:versionCode="1" android:versionName="0.1.0">
<uses-sdk android:minSdkVersion="23" android:targetSdkVersion="32"/>
<uses-permission android:name="android.permission.INTERNET"/>
<uses-feature android:name="android.hardware.touchscreen" android:required="false"/>
<uses-feature android:name="android.software.leanback" android:required="false"/>
<uses-feature android:name="android.hardware.gamepad" android:required="false"/>
<application android:label="$label" android:icon="@drawable/banner" android:banner="@drawable/banner" android:theme="@android:style/Theme.Material.NoActionBar" android:hardwareAccelerated="true" android:usesCleartextTraffic="true" android:allowBackup="false">
<activity android:name="app.familytv.shell.MainActivity" android:exported="true" android:screenOrientation="landscape" android:configChanges="keyboard|keyboardHidden|orientation|screenSize|screenLayout|uiMode" android:windowSoftInputMode="adjustResize"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LEANBACK_LAUNCHER"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity>
</application></manifest>
XML
  "$bt/aapt2" link -I "$jar" --manifest "build/$mode/AndroidManifest.xml" -A "build/$mode/assets" -o "build/$mode/unsigned.apk" build/resources.zip
  (cd build/dex && zip -q "../$mode/unsigned.apk" classes.dex)
  "$bt/zipalign" -f 4 "build/$mode/unsigned.apk" "build/out/$stem-0.1.0-unsigned.apk"
  "$bt/aapt" dump badging "build/out/$stem-0.1.0-unsigned.apk" | grep -E "package:|leanback-launchable-activity"
done
