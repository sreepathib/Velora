# Velora

Velora is an Android music player project at the development-scaffold stage. Kotlin and Jetpack Compose provide the Android build configuration. Gradle invokes Cargo to package an empty Rust UniFFI component for arm64-v8a and armeabi-v7a. The debug APK verifies the build and has no launcher activity.

## Build in a Codespace

Open the repository in its devcontainer. The setup script installs missing tools and prompts for Android SDK license acceptance when needed. From the repository root, run:

```bash
scripts/setup-dev.sh
scripts/verify-dev.sh
```

Verification assembles the debug APK, inspects both native libraries, and checks the APK signature. Find it at `app/build/outputs/apk/debug/app-debug.apk`. The Android debug APK workflow runs the same verification on pull requests and pushes to main. See [environment details](ENVIRONMENT.md).

Velora's original code is licensed under [GPL-3.0-only](LICENSE). See [third-party notices](THIRD_PARTY_NOTICES.md) for upstream components.
