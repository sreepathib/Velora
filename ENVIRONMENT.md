# Project Velora development environment

Installed in the remote Codespace on 2026-12-01, in `/workspaces/codespaces-blank/Velora`. The initial scaffold has been extended with the Phase 2 local player. See the README for playback controls and device verification.

## Host and tools

The initial inspection found Ubuntu 24.04.5 LTS, kernel 6.8.0-1070-azure, 2 x86-64 CPUs, 7.8 GiB RAM (5.7 GiB available), and no swap. The workspace volume had 17 GiB available out of 32 GiB. The temporary volume had 38 GiB available. The existing Linux toolchain supplied build-essential 12.10ubuntu1, pkg-config 1.8.1, Git, curl, zip, unzip and CA certificates.

| Component | Installed and selected |
| --- | --- |
| Java | Preinstalled Microsoft OpenJDK **21.0.13.0.2**, including javac |
| Android build | Gradle wrapper **8.13**, Android Gradle Plugin **8.11.1**, Java/Kotlin bytecode target 17 |
| Android SDK | Command-line Tools **19.0** (13114758), Android 16 **API 36 revision 2**, Build Tools **35.0.0**, Platform-Tools **37.0.3**, adb **1.0.41** |
| Android NDK | **r27c**, side-by-side revision **27.2.12479018**, Android Clang **18.0.3** |
| Rust | Stable release **1.95.0**, Cargo **1.95.0**, Rustup **1.28.2**, cargo-ndk **4.1.2** |
| Targets | `aarch64-linux-android` → `arm64-v8a`, `armv7-linux-androideabi` → `armeabi-v7a`. Native and Android minimum API **26**, compile and target API **36**. |

The image also supplied JDK 25 and Gradle 9.8.2. Velora selects JDK 21 and downloads the checksum-pinned Gradle binary distribution through its wrapper. Kotlin 2.2.20 supports Gradle 8.13 and AGP 8.11.1. [Android compatibility table](https://developer.android.com/build/releases/agp-8-11-0-release-notes) · [Kotlin Gradle compatibility](https://kotlinlang.org/docs/gradle-configure-project.html)

## Initial scaffold dependency selections

| Area | Versions configured |
| --- | --- |
| Kotlin and UI | Kotlin and Compose compiler plugin 2.2.20, Compose BOM 2025.06.01, Compose UI 1.8.3, Material 3 1.3.2 |
| Playback | Media3 ExoPlayer 1.7.1 |
| Persistence | Room runtime and compiler 2.7.2, KSP 2.2.20-2.0.3, AndroidX SQLite framework driver 2.5.2 (uses the device's SQLite), Preferences DataStore 1.1.7 |
| Networking and images | OkHttp 4.12.0, Coil Compose and its OkHttp loader 3.2.0, Kotlin Coroutines Android 1.10.2 |
| Native | UniFFI 0.29.4, Android JNA AAR 5.17.0, RustFFT 6.4.1 |
| Optional Rust networking | Cargo feature `network` enables Tokio 1.54.1, Reqwest 0.12.28 with rustls, and UniFFI's Tokio support |

Android versions live in [the Gradle catalog](gradle/libs.versions.toml). The [native manifest](native/Cargo.toml) and [Cargo.lock](Cargo.lock) define the Rust graph. Phase 2 uses bundled SQLite via rusqlite in the native crate. Room, KSP, DataStore and the image/network libraries are inactive in the app. UniFFI generates Kotlin bindings under the ignored app build directory from a host build of the same crate used for Android.

## Reproduce or verify

Run these from the repository root in the Codespace or another x86-64 Ubuntu devcontainer.

```bash
scripts/setup-dev.sh
scripts/verify-dev.sh
```

Setup reuses compatible tools, installs missing Linux packages, and removes its temporary installation archives. It persists the JDK, SDK, NDK and Cargo paths in `~/.config/velora/env.sh` and adds shell startup hooks. An already-open terminal can load the settings immediately.

```bash
. "$HOME/.config/velora/env.sh"
./gradlew :app:assembleDebug
```

In this Codespace, the SDK lives at `~/Android/Sdk`, the NDK at `$ANDROID_HOME/ndk/27.2.12479018`, and Cargo at `~/.cargo/bin`. Gradle compiles both Rust targets with cargo-ndk and packages the resulting shared libraries automatically. Build output lands in `app/build/outputs/apk/debug/app-debug.apk`.

The [devcontainer](.devcontainer/devcontainer.json) pins the Ubuntu 24.04 image by digest and runs the same setup script after creation. Setup pins the SDK API, Build Tools, NDK, CLI, Rust release and Gradle distribution. Fresh installations use the JDK 21 security update available on the host and Google's available patch revisions of the API 36 platform and platform-tools packages.

Google's SDK manager recorded acceptance for the requested packages in this Codespace. A Git-ignored, Codespace-specific receipt lets setup reuse that decision after a rebuild. On a new Codespace, review the agreement and answer the setup prompt. For unattended creation, set `VELORA_ACCEPT_ANDROID_SDK_LICENSE=1` in that environment after accepting. If a noninteractive first setup stops for consent, run the setup script in its terminal. [Android SDK License Agreement](https://developer.android.com/studio/terms)

The [APK workflow](.github/workflows/android.yml) runs the setup and verification scripts on Ubuntu 24.04 for pull requests, pushes to main, and manual dispatch. It uploads the verified debug APK for three days. It can use the runner's existing license acceptance or the repository variable `VELORA_ACCEPT_ANDROID_SDK_LICENSE` after acceptance for that environment. SDKs, build outputs, caches, local license receipts and signing keys stay outside version control.

## Verification record

- Setup ran twice against the installed toolchain. A new Bash login shell resolved JDK 21, Cargo, cargo-ndk, sdkmanager, adb and the selected NDK.
- The Gradle wrapper JAR matched Gradle's published SHA-256. The wrapper verified its binary distribution. The SDK manager listed the requested platform, Build Tools, platform-tools and NDK, and the CLI reported 19.0.
- The debug APK assembled with the configured Android dependency graph. NDK readelf verified the packaged `libvelora_native.so` as a linked AArch64 shared object for arm64-v8a and a 32-bit ARM shared object for armeabi-v7a. Android apksigner verified the debug signature (APK Signature Scheme v2).
- The optional networking dependency graph passed `cargo ndk -t arm64-v8a -t armeabi-v7a --platform 24 check --release --locked --features network`. Its temporary build directory was removed.
- The SDK and NDK together occupy about 2.4 GiB. The Rustup installation occupies about 827 MiB. After verification the workspace volume had about 12 GiB free. The temporary Rustup installer, command-line tools ZIP and Gradle distribution ZIP were discarded. Cargo and Gradle retain their dependency caches for subsequent builds.

## Remaining blockers and verification scope

Local toolchain and APK build checks passed. Hosted verification results are available in the repository’s Android debug APK workflow history. The pinned devcontainer image manifest was verified for linux/amd64, and the post-create setup command was exercised in the current Codespace. A fresh container rebuild and Android device execution were outside this verification run.

## Phase 2 verification

On 2026-12-01 the original scaffold built from a clean Git archive. The Phase 2 player passed three Rust unit tests and a Kotlin/JVM integration test against the generated UniFFI bindings and host native library. The APK signature and both packaged ARM shared libraries passed the verification script. No device was attached for audible playback, background notification, or Bluetooth acceptance testing.

## Phase 3 native YouTube Music integration

The app uses the Kotlin `:innertube` module for online browsing and playback resolution. Rust networking is an opt-in legacy Cargo feature. The catalog cache holds up to eight pages for five minutes. Audio resolution happens on the Media3 loader thread when an online queue item opens. Short reopens can reuse the current rendition for up to thirty seconds, subject to the URL expiry. Local files keep their existing MediaStore playback path.

The build reads the non-secret protocol revision from `VELORA_INNERTUBE_CLIENT_VERSION`. GitHub Actions can read it from the repository variable of the same name. Set it only for an authorized deployment. With no revision supplied the APK builds, runs its offline library and displays the provider configuration status in its online view.

Kotlin fixtures exercise catalog requests, continuation parsing, visitor-session propagation, bitrate selection and provider denials. Kotlin/JVM tests exercise the local library through the generated Rust bindings. Live InnerTube catalog responses, audible online playback, Bluetooth and on-device resource consumption have not been verified. The build configuration and tests establish no claim of performance improvement over ArchiveTune.

Run the Kotlin backend fixtures with `./gradlew :innertube:test`. For an authorized live check, set `VELORA_INNERTUBE_CLIENT_VERSION` and `VELORA_TEST_VIDEO_ID` for a permitted recording, then run `./gradlew :innertube:test --tests '*LivePlaybackTest' --rerun-tasks`. The check resolves a stream and requests its first byte range. Audible Media3 playback requires a device check.
