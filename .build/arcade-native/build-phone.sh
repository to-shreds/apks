#!/usr/bin/env bash
set -euo pipefail
root="$1"; output="$2"; bt="$ANDROID_HOME/build-tools/35.0.0"; jar="$ANDROID_HOME/platforms/android-35/android.jar"; tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/gen" "$tmp/classes" "$tmp/dex"
"$bt/aapt" package -f -m --custom-package com.familyarcade.platform -M "$root/app/src/main/AndroidManifest.xml" -S "$root/app/src/main/res" -I "$jar" -J "$tmp/gen" -F "$tmp/resources.apk"
mapfile -t sources < <(find "$root/app/src/main/java" "$tmp/gen" -name '*.java' -type f)
javac --release 8 -encoding UTF-8 -classpath "$jar" -d "$tmp/classes" "${sources[@]}"
mapfile -t classes < <(find "$tmp/classes" -name '*.class' -type f)
"$bt/d8" --min-api 23 --lib "$jar" --output "$tmp/dex" "${classes[@]}"
(cd "$tmp/dex" && zip -q "$tmp/resources.apk" classes.dex)
"$bt/zipalign" -f 4 "$tmp/resources.apk" "$output"
