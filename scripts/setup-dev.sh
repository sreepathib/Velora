#!/usr/bin/env bash
# Install the pinned Velora toolchain on an x86-64 Debian/Ubuntu host.
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ $(uname -s)-$(uname -m) != Linux-x86_64 ]]; then
    echo 'The Android NDK host binaries in this setup require x86-64 Linux.' >&2
    exit 1
fi

scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
download() {
    curl --fail --silent --show-error --location --retry 3 "$1" -o "$2"
    printf '%s  %s\n' "$3" "$2" | sha256sum --check
}

find_java() {
    local candidate
    for candidate in "${JAVA_HOME:-}" "${JAVA_HOME_21_X64:-}" \
        /usr/lib/jvm/*21* /usr/local/sdkman/candidates/java/21* \
        "$HOME"/.sdkman/candidates/java/21*; do
        if [[ -n $candidate && -x "$candidate/bin/javac" ]] &&
            [[ $("$candidate/bin/javac" -version) == 'javac 21.'* ]]; then
            export JAVA_HOME="$candidate"
            return 0
        fi
    done
    return 1
}

missing=()
for package in ca-certificates curl unzip zip git build-essential pkg-config; do
    if [[ $(dpkg-query -W -f='${db:Status-Status}' "$package" 2>/dev/null || true) != installed ]]; then
        missing+=("$package")
    fi
done
find_java || missing+=(openjdk-21-jdk-headless)
if (( ${#missing[@]} )); then
    elevate=()
    if (( EUID != 0 )); then elevate=(sudo); fi
    "${elevate[@]}" apt-get update -qq
    "${elevate[@]}" apt-get install -y --no-install-recommends "${missing[@]}"
fi
find_java

export CARGO_HOME="${CARGO_HOME:-$HOME/.cargo}"
export PATH="$JAVA_HOME/bin:$CARGO_HOME/bin:$PATH"
rust_version=$(awk -F'"' '/^channel =/ {print $2}' rust-toolchain.toml)
if ! command -v rustup >/dev/null; then
    download https://static.rust-lang.org/rustup/archive/1.28.2/x86_64-unknown-linux-gnu/rustup-init \
        "$scratch/rustup-init" 20a06e644b0d9bd2fbdbfd52d42540bdde820ea7df86e92e533c073da0cdd43c
    chmod +x "$scratch/rustup-init"
    "$scratch/rustup-init" -y --no-modify-path --profile minimal --default-toolchain "$rust_version"
fi
if ! rustup run "$rust_version" rustc --version >/dev/null 2>&1; then
    rustup toolchain install "$rust_version" --profile minimal
fi
rustup target add --toolchain "$rust_version" aarch64-linux-android armv7-linux-androideabi
if [[ $(cargo ndk --version 2>/dev/null || true) != *' 4.1.2' ]]; then
    cargo install cargo-ndk --locked --version 4.1.2
fi

export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/27.2.12479018"
export ANDROID_NDK_ROOT="$ANDROID_NDK_HOME"
cli="$ANDROID_HOME/cmdline-tools/19.0"
license_url=https://developer.android.com/studio/terms
# Only the requested stable packages use this SDK agreement. Let sdkmanager
# present any revised terms rather than blanket-accepting future licenses.
license_revision=24333f8a63b6825ea9c5514f83c2829b004d1fee
license_file="$ANDROID_HOME/licenses/android-sdk-license"
receipt=.devcontainer/.android-license.local
codespace_receipt="${CODESPACE_NAME:-} $license_revision"
accepted=false
if grep -Fqx "$license_revision" "$license_file" 2>/dev/null; then
    accepted=true
elif [[ -n ${CODESPACE_NAME:-} ]] && grep -Fqx "$codespace_receipt" "$receipt" 2>/dev/null; then
    accepted=true
elif [[ ${VELORA_ACCEPT_ANDROID_SDK_LICENSE:-} == 1 ]]; then
    accepted=true
elif [[ -t 0 ]]; then
    printf 'Review the Android SDK License Agreement at %s\nAccept for this environment? [y/N] ' "$license_url"
    read -r reply
    [[ $reply == [yY] ]] && accepted=true
fi
if [[ $accepted != true ]]; then
    printf 'Android setup needs acceptance of %s. Run scripts/setup-dev.sh in a terminal, or set VELORA_ACCEPT_ANDROID_SDK_LICENSE=1 after reviewing the agreement.\n' "$license_url" >&2
    exit 2
fi
if [[ ! -x "$cli/bin/sdkmanager" ]]; then
    for candidate in "$ANDROID_HOME"/cmdline-tools/*; do
        if [[ -x "$candidate/bin/sdkmanager" ]] && grep -Eq '^Pkg.Revision[[:space:]]*=[[:space:]]*19\.0$' "$candidate/source.properties"; then
            cli="$candidate"
            break
        fi
    done
fi
if [[ ! -x "$cli/bin/sdkmanager" ]]; then
    download https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip \
        "$scratch/tools.zip" 7ec965280a073311c339e571cd5de778b9975026cfcbe79f2b1cdcb1e15317ee
    mkdir -p "$ANDROID_HOME/cmdline-tools"
    unzip -q "$scratch/tools.zip" -d "$scratch"
    mv -T "$scratch/cmdline-tools" "$cli"
    rm "$scratch/tools.zip"
fi
export PATH="$cli/bin:$ANDROID_HOME/platform-tools:$PATH"
packages=()
[[ -f "$ANDROID_HOME/platforms/android-36/android.jar" ]] || packages+=('platforms;android-36')
[[ -x "$ANDROID_HOME/build-tools/35.0.0/aapt2" ]] || packages+=('build-tools;35.0.0')
[[ -x "$ANDROID_HOME/platform-tools/adb" ]] || packages+=(platform-tools)
[[ -x "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/clang" ]] || packages+=('ndk;27.2.12479018')
if (( ${#packages[@]} )); then
    # Record acceptance only for the known license revision presented above.
    mkdir -p "$ANDROID_HOME/licenses"
    if ! grep -Fqx "$license_revision" "$license_file" 2>/dev/null; then
        printf '\n%s\n' "$license_revision" >> "$license_file"
    fi
    sdkmanager --sdk_root="$ANDROID_HOME" --install "${packages[@]}"
fi

# sdkmanager can finish successfully after the user declines a new agreement.
for required in "$ANDROID_HOME/platforms/android-36/android.jar" \
    "$ANDROID_HOME/build-tools/35.0.0/aapt2" "$ANDROID_HOME/platform-tools/adb" \
    "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/clang"; do
    [[ -f "$required" ]] || { echo "Missing SDK component: $required" >&2; exit 1; }
done

# Codespaces preserves the workspace when it recreates the container home.
if [[ -n ${CODESPACE_NAME:-} ]] && grep -Fqx "$license_revision" "$license_file"; then
    printf '%s\n' "$codespace_receipt" > "$receipt"
fi

config="$HOME/.config/velora"
mkdir -p "$config"
{
    printf 'export JAVA_HOME=%q\n' "$JAVA_HOME"
    printf 'export ANDROID_HOME=%q\n' "$ANDROID_HOME"
    printf 'export ANDROID_NDK_HOME=%q\n' "$ANDROID_NDK_HOME"
    printf 'export ANDROID_NDK_ROOT=%q\n' "$ANDROID_NDK_HOME"
    printf 'export CARGO_HOME=%q\n' "$CARGO_HOME"
    prefix="$JAVA_HOME/bin:$cli/bin:$ANDROID_HOME/platform-tools:$CARGO_HOME/bin"
    printf 'case "$PATH:" in %q:*) ;; *) export PATH=%q:"$PATH" ;; esac\n' "$prefix" "$prefix"
} > "$config/env.sh"
hook='[ -r "$HOME/.config/velora/env.sh" ] && . "$HOME/.config/velora/env.sh"'
profiles=("$HOME/.bashrc" "$HOME/.profile")
for file in "$HOME/.bash_profile" "$HOME/.bash_login" "$HOME/.zshrc"; do
    [[ ! -f "$file" ]] || profiles+=("$file")
done
for file in "${profiles[@]}"; do
    grep -Fqx "$hook" "$file" 2>/dev/null || printf '\n%s\n' "$hook" >> "$file"
done
java -version
rustc --version
cargo --version
cargo ndk --version
"$cli/bin/sdkmanager" --version
./gradlew --version
