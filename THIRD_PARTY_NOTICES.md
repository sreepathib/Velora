# Third-party notices

The Gradle 8.13 wrapper JAR and launch scripts are distributed with this repository. Copyright the original Gradle authors. Their Apache License 2.0 terms are reproduced in [the wrapper license](licenses/Gradle-Wrapper.txt). The launch scripts retain their upstream headers.

The build retrieves the following separately maintained components. Their licenses apply to the respective components.

| Components | Upstream licensing |
| --- | --- |
| Kotlin, Kotlin Coroutines, KSP, Android Gradle Plugin, AndroidX Compose, Material 3, Media3, Room, AndroidX SQLite, DataStore, OkHttp and Coil | Apache-2.0 |
| JNA | LGPL-2.1-or-later or Apache-2.0 |
| UniFFI | MPL-2.0 |
| RustFFT and Reqwest | MIT or Apache-2.0 |
| Tokio, rusqlite and libsqlite3-sys | MIT |
| rand and thiserror | MIT or Apache-2.0 |
| Bundled SQLite engine | Public domain |

Consult the [Android version catalog](gradle/libs.versions.toml), [Android build configuration](app/build.gradle), and [Cargo lockfile](Cargo.lock) for component identities and versions. Transitive libraries retain their own upstream licenses. Google's Android SDK and NDK are installed separately under the Android SDK License Agreement and applicable component licenses.


## ArchiveTune reference review

Reviewed ArchiveTune at commit `210a0f430f50981cde5dda262804e7cb3a2939f1`, whose repository includes the GNU GPL v3 license. Its LocalSongScanner queries MediaStore after checking permission, LocalMediaIndexer handles indexing files, MusicDatabase maps the library with Room, and MusicService integrates the playback session with Android. Velora independently implements permission-aware content-URI discovery and a Media3 session, with library reconciliation and storage in Rust. No ArchiveTune code or assets are included. [Reviewed sources](https://github.com/rukamori/ArchiveTune/tree/210a0f430f50981cde5dda262804e7cb3a2939f1/app/src/main/kotlin/moe/rukamori/archivetune)

### InnerTube reference

ArchiveTune revision 210a0f430f50981cde5dda262804e7cb3a2939f1 separates paginated search (OnlineSearchViewModel), playlist browsing (OnlinePlaylistViewModel), related music (SearchDiscoveryRepository) and playback format resolution (YTPlayerUtils). Velora follows that architecture with an independently written Rust transport and renderer parser, original Compose screens and its existing Media3 service. No ArchiveTune source or assets were imported. The upstream GPL license and YouTube's provider terms apply to different activities. [ArchiveTune source](https://github.com/rukamori/ArchiveTune/tree/210a0f430f50981cde5dda262804e7cb3a2939f1) · [YouTube terms](https://www.youtube.com/static?template=terms)
