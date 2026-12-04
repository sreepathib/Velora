# Velora

Velora 1.0 is an independent Android music player for Android 7.0 or later on arm64-v8a and armeabi-v7a. The release branch ports ArchiveTune’s library navigation, track rows, mini player and Media3 library service to Velora’s existing offline music library. Its Android application ID is `dev.velora`.

Grant audio access to index the device’s music. Search by title, artist or album. Open a track’s **Options** to favorite it, enqueue it or add it to a named playlist. The library also includes recent listening history. Use **Rescan** after changing files. Playback continues in the background with notification and headset controls. Favorites, history and playlists persist in the device database. The active queue lasts for the playback service session.

**YouTube Music** provides search, discovery, related tracks and public playlist browsing when the build has authorized InnerTube access. For an authorized deployment, configure the repository variable `VELORA_INNERTUBE_CLIENT_VERSION` with the authorized WEB_REMIX revision. The default build opens the offline library without provider configuration. Playback requests a direct audio URL when Media3 opens the track. A provider challenge, unavailable recording or protected format can prevent playback.

The Kotlin backend keeps up to eight catalog pages for five minutes and briefly reuses the active audio URL. The HTTP audio cache uses up to 64 MiB of app cache storage and follows HTTP cache directives. Range responses may require fresh network access. Auto quality selects a lower bitrate on metered networks. The pre-existing Rust core handles local library storage, metadata and queue ordering.

## Development APK

Pushes to `release/velora-v1` run **Android debug APK** on GitHub Actions. Download **velora-debug** from the successful run for the desired commit. CI runs `scripts/setup-dev.sh` and `scripts/verify-dev.sh`, including offline fixtures, Kotlin/Rust integration, APK signature validation and native-library checks for both ARM ABIs. SDK installation requires acceptance of the Android SDK license as described in [the environment guide](ENVIRONMENT.md).

Before promoting the branch to main, install the development APK on an ARM Android device. Check scanning, playlist persistence, seek and skip, playback with the screen locked, headset and notification controls. Test authorized online search and playback separately and record network use and playback performance on the device.

Tap **Velora** in the app for attribution, GPL terms and corresponding source. The application is distributed under GPLv3. [License](LICENSE) · [Third-party notices and source revisions](THIRD_PARTY_NOTICES.md)
