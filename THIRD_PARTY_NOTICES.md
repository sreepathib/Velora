# Third-party notices

The Gradle 8.13 wrapper JAR and launch scripts are distributed with this repository. Copyright the original Gradle authors. Their Apache License 2.0 terms are reproduced in [the wrapper license](licenses/Gradle-Wrapper.txt). The launch scripts retain their upstream headers.

The build retrieves the following separately maintained components. Their licenses apply to the respective components.

| Components | Upstream licensing |
| --- | --- |
| Kotlin, Kotlin Coroutines, KSP, Android Gradle Plugin, AndroidX Compose, Material 3, Media3, Room, AndroidX SQLite, DataStore, OkHttp, Okio, Gson and Coil | Apache-2.0 |
| JNA | LGPL-2.1-or-later or Apache-2.0 |
| UniFFI | MPL-2.0 |
| RustFFT and Reqwest | MIT or Apache-2.0 |
| Tokio, rusqlite and libsqlite3-sys | MIT |
| rand and thiserror | MIT or Apache-2.0 |
| Bundled SQLite engine | Public domain |

Consult the [Android version catalog](gradle/libs.versions.toml), [Android build configuration](app/build.gradle), and [Cargo lockfile](Cargo.lock) for component identities and versions. Transitive libraries retain their own upstream licenses. Google's Android SDK and NDK are installed separately under the Android SDK License Agreement and applicable component licenses.


## ArchiveTune reference review

Reviewed ArchiveTune at commit `210a0f430f50981cde5dda262804e7cb3a2939f1`, whose repository includes the GNU GPL v3 license. Its LocalSongScanner queries MediaStore after checking permission, LocalMediaIndexer handles indexing files, MusicDatabase maps the library with Room, and MusicService integrates the playback session with Android. Velora independently implements permission-aware content-URI discovery and a Media3 session, with library reconciliation and storage in Rust. [Reviewed sources](https://github.com/rukamori/ArchiveTune/tree/210a0f430f50981cde5dda262804e7cb3a2939f1/app/src/main/kotlin/moe/rukamori/archivetune)

### InnerTube reference

ArchiveTune revision 210a0f430f50981cde5dda262804e7cb3a2939f1 separates paginated search (OnlineSearchViewModel), playlist browsing (OnlinePlaylistViewModel), related music (SearchDiscoveryRepository) and playback format resolution (YTPlayerUtils). Velora follows that separation in its Kotlin backend, Compose screens and Media3 service. The upstream GPL license and YouTube's provider terms apply to different activities. [ArchiveTune source](https://github.com/rukamori/ArchiveTune/tree/210a0f430f50981cde5dda262804e7cb3a2939f1) · [YouTube terms](https://www.youtube.com/static?template=terms)

### Kotlin playback cache

Velora's `MusicStreamCache.kt` adapts the per-key locking and cache recheck from ArchiveTune's `YTPlayerUtils.playerResponseForPlayback` at the revision above. Copyright © 2026 Rukamori and contributors, licensed under GPLv3. The adaptation uses JVM monitors on Media3 loading threads and keeps one rendition in memory. [Upstream implementation](https://github.com/rukamori/ArchiveTune/blob/210a0f430f50981cde5dda262804e7cb3a2939f1/app/src/main/kotlin/moe/rukamori/archivetune/utils/YTPlayerUtils.kt#L617-L649) · [License](LICENSE)

### Kotlin provider backend

The `:innertube` module includes GPLv3 adaptations of ArchiveTune Core's `Context`, `ResponseContext`, `BrowseBody`, `SearchBody`, `NextBody`, `PlayerBody` and `PlayerResponse` from commit `c331f66f3cfb7b1dfcf77599eb284a9a4974c55a`. These models retain their upstream copyright headers. Velora uses Gson to encode the fields needed by its catalog and player, and to recognize DRM-marked formats. The transport follows Core's search, browse and next continuation conventions. The repository license reproduces Core's GPLv3 text. [Pinned Core models](https://github.com/rukamori/core/tree/c331f66f3cfb7b1dfcf77599eb284a9a4974c55a/src/main/kotlin/moe/rukamori/archivetune/innertube/models) · [License](LICENSE)

`DirectAudio.kt` adapts the audio eligibility and bitrate ordering from ArchiveTune's `YTPlayerUtils.selectAudioFormatCandidates` for directly supplied HTTPS audio and Velora's quality settings. Copyright © 2026 Rukamori and contributors, licensed under GPLv3. [Pinned upstream selector](https://github.com/rukamori/ArchiveTune/blob/210a0f430f50981cde5dda262804e7cb3a2939f1/app/src/main/kotlin/moe/rukamori/archivetune/utils/YTPlayerUtils.kt#L1316-L1372)
