#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
root="${RUNNER_TEMP:-/tmp}/family-tv-test"
mkdir -p "$root/classes" "$root/node"
curl --fail --silent --show-error --retry 3 https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar -o "$root/json.jar"
javac -cp "$root/json.jar" -d "$root/classes" tests/jvm/android/content/res/AssetManager.java src/app/familytv/shell/RoomServer.java tests/jvm/app/familytv/shell/TestServer.java
npm install --prefix "$root/node" --no-fund --no-audit playwright@1.62.1
"$root/node/node_modules/.bin/playwright" install --with-deps chromium
NODE_PATH="$root/node/node_modules" FAMILY_TV_TEST_CLASSPATH="$root/classes:$root/json.jar" node tests/browser.test.cjs
