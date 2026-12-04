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

### Velora 1.0 port, 2026-12-04

Copyright © Rukamori and the ArchiveTune contributors for their respective work. This is an independently modified distribution by Velora. The pinned application sources supplied ChipsRow, NavigationTitle, PlayingIndicator, the song-row layout from Items, and the metadata and transport controls from MiniPlayerComponents. The MusicService player setup and MediaLibrarySessionCallback browsing methods were adapted to the API 24 Media3 service, trusted controllers and Velora’s offline database. The seven transport and navigation vector resources come from the same application revision. The launcher uses the Velora.ico supplied with this project. [ArchiveTune sources](https://github.com/rukamori/ArchiveTune/tree/210a0f430f50981cde5dda262804e7cb3a2939f1) · [Upstream license](licenses/ArchiveTune.txt) · [Core license](licenses/ArchiveTune-Core.txt)

The release reuses the Kotlin provider and cache adaptations from Velora revision 71848b029. The pinned Core source supplies the request and response model definitions. Gradle retrieves Gson (Apache-2.0), OkHttp (Apache-2.0), and the Media3 OkHttp datasource (Apache-2.0). Material Symbols artwork is copyright its respective Google contributors under Apache-2.0. [Material icons license](https://github.com/google/material-design-icons/blob/master/LICENSE)

ArchiveTune’s .NO_AI policy prohibits AI-generated contributions to its project, including translations, issues, comments and patches, and asks agents to refuse interaction with its repository. This downstream port used AI assistance with the local reference checkout. The release is maintained in sreepathib/Velora. [Upstream contribution policy](https://github.com/rukamori/ArchiveTune/blob/210a0f430f50981cde5dda262804e7cb3a2939f1/.NO_AI/README.md)

The upstream tree pins IconPack at 950d41259ef32b8f3ffef5651e6bf668c5790e15, lyrics at 182e0d3a86bb94c9f5e5b7d90b8f91f7cee1c8ec and morideobfuscator at 6aa25ae22ed40db52fa235000db358fb85234d51. These modules are outside the release build. Velora supplies its own launcher and uses only direct, provider-supplied audio.
