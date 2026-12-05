#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew :app:assembleFossMobileUniversalDebug :app:testFossMobileUniversalDebugUnitTest --no-daemon --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process --console=plain
apk=app/build/outputs/apk/fossMobileUniversal/debug/app-foss-mobile-universal-debug.apk
tools=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)
"$tools/apksigner" verify "$apk"
"$tools/aapt" dump badging "$apk" > "$RUNNER_TEMP/velora-badging"
grep -E "^package: name='dev.velora'.*versionName='1.0.0'" "$RUNNER_TEMP/velora-badging"
grep -Fx "application-label:'Velora'" "$RUNNER_TEMP/velora-badging"
for abi in armeabi-v7a arm64-v8a x86_64; do
    unzip -p "$apk" "lib/$abi/libarchivetune_usb.so" > "$RUNNER_TEMP/velora-usb.so"
    file "$RUNNER_TEMP/velora-usb.so"
done
mkdir -p app/build/outputs/apk/debug
cp "$apk" app/build/outputs/apk/debug/app-debug.apk
