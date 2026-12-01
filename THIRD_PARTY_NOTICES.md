# Third-party notices

The Gradle 8.13 wrapper JAR and launch scripts are distributed with this repository. Copyright the original Gradle authors. Their Apache License 2.0 terms are reproduced in [the wrapper license](licenses/Gradle-Wrapper.txt). The launch scripts retain their upstream headers.

The build retrieves the following separately maintained components. Their licenses apply to the respective components.

| Components | Upstream licensing |
| --- | --- |
| Kotlin, Kotlin Coroutines, KSP, Android Gradle Plugin, AndroidX Compose, Material 3, Media3, Room, AndroidX SQLite, DataStore, OkHttp and Coil | Apache-2.0 |
| JNA | LGPL-2.1-or-later or Apache-2.0 |
| UniFFI | MPL-2.0 |
| RustFFT and Reqwest | MIT or Apache-2.0 |
| Tokio | MIT |
| SQLite engine supplied by Android | Public domain |

Consult the [Android version catalog](gradle/libs.versions.toml), [Android build configuration](app/build.gradle), and [Cargo lockfile](Cargo.lock) for component identities and versions. Transitive libraries retain their own upstream licenses. Google's Android SDK and NDK are installed separately under the Android SDK License Agreement and applicable component licenses.
