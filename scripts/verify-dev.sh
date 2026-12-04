#!/usr/bin/env bash
# Run a full debug build and inspect what was actually packaged for each ABI.
set -euo pipefail
cd "$(dirname "$0")/.."
. "$HOME/.config/velora/env.sh"
java -version
javac -version
rustup --version
rustc --version
cargo --version
cargo ndk --version
rustup target list --installed
sdkmanager --sdk_root="$ANDROID_HOME" --list_installed
adb version
toolchain="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
"$toolchain/clang" --version
./gradlew --version
cargo test --locked --lib
./gradlew --no-daemon :innertube:test :app:testDebugUnitTest :app:assembleDebug
apk=app/build/outputs/apk/debug/app-debug.apk
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
for abi in arm64-v8a armeabi-v7a; do
    machine=ARM
    [[ $abi != arm64-v8a ]] || machine=AArch64
    # Appetize Android 11 supports ARM binaries. Check both sides of the UniFFI bridge.
    for library in libvelora_native.so libjnidispatch.so; do
        unzip -p "$apk" "lib/$abi/$library" > "$scratch/library.so"
        "$toolchain/llvm-readelf" -h "$scratch/library.so" > "$scratch/header"
        grep -Eq "Machine:[[:space:]]+$machine$" "$scratch/header"
        grep -Eq 'Type:[[:space:]]+DYN' "$scratch/header"
        printf '%s contains %s for %s (%s)\n' "$apk" "$library" "$abi" "$machine"
    done
done
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify "$apk"
