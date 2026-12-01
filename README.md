# Velora

Velora is a local music player for Android 7.0 and later on arm64-v8a and armeabi-v7a devices. Grant audio access on first launch to index songs that Android MediaStore classifies as music. Use **Rescan** after adding or deleting files.

Tap a song to play the current filtered list. The library menu switches between songs, favorites, recent listening history, named playlists, and the playback queue. **Options** on a track lets you favorite it, enqueue it, or add it to a new or existing playlist. The transport provides seeking, previous/next, a one-shot queue shuffle that keeps the current track, and repeat off/one/all. Playback continues when the activity closes, with transport controls in the Android media notification and on compatible headsets.

## Architecture and verification

Rust owns metadata normalization, library reconciliation, Unicode search, playlists, favorites, listening history, and queue ordering. A transaction updates the bundled SQLite database after a successful MediaStore query. Kotlin uses generated UniFFI bindings to access the Rust core. ExoPlayer owns the live timeline in a MediaSessionService. Library data survives process restarts; the playback queue lasts for the service session.

The verification script runs Rust unit tests, a Kotlin-to-Rust SQLite integration test on the build host, and dual-ABI APK checks. On an attached ARM Android device, run `./gradlew connectedDebugAndroidTest` to exercise the same bindings against the packaged native library. For playback acceptance, load two music files, test seek/skip/repeat, background the activity, and operate the notification and headset controls.

## Build in a Codespace

Open the repository in its devcontainer. The setup script installs missing tools and prompts for Android SDK license acceptance when needed. From the repository root, run:

```bash
scripts/setup-dev.sh
scripts/verify-dev.sh
```

Verification assembles the debug APK, inspects both native libraries, and checks the APK signature. Find it at `app/build/outputs/apk/debug/app-debug.apk`. The Android debug APK workflow runs the same verification on pull requests and pushes to main. See [environment details](ENVIRONMENT.md).

Velora's original code is licensed under [GPL-3.0-only](LICENSE). See [third-party notices](THIRD_PARTY_NOTICES.md) for upstream components.
