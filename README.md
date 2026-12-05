# Velora

Velora 1.0.0 is an independent GPLv3 Android music player based on ArchiveTune. It includes the upstream Compose library, player, search, playlists, lyrics, downloads, MediaSession service, notifications, settings and provider integrations. Mobile builds require Android 8.0 or later. The Android application ID is `dev.velora`.

## Install the development build

Open the latest successful **Android debug APK** run on the release branch. Download and extract **velora-debug**, then install the APK on Android or run `adb install -r app-debug.apk`. The run summary also links to the shared Appetize emulator. Android requires matching signing keys for an in-place update.

## Build and provider access

GitHub Actions runs `scripts/setup-dev.sh` to bundle the pinned JavaScript runtime and `scripts/verify-dev.sh` to assemble and test the FOSS mobile universal debug APK. The independent Rust library is retained separately. The v1 APK uses ArchiveTune’s original Android storage and playback architecture.

Guest playback uses the provider’s guest session. Availability depends on the recording, account, region, network and provider verification. For integrations that require an authorized Android client API key, the build accepts the public client identifier through VELORA_PROVIDER_API_KEY. Private credentials do not belong in an APK.

See the in-app About screen, [third-party notices](THIRD_PARTY_NOTICES.md), [GPLv3](LICENSE) and [privacy notice](PRIVACY.md).
