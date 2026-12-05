# Android build environment

The release workflow builds the FOSS mobile universal debug APK on GitHub-hosted Ubuntu with JDK 21. The tracked Gradle wrapper, version catalog, npm lockfile and Android build scripts pin the application toolchain. Mobile builds require API 26 or later. The native USB component uses CMake and the NDK. The pre-existing Rust library is outside the Android build.

The workflow bundles the JavaScript runtime from source, assembles the APK, runs host-side variant tests, verifies the APK signature and manifest, and checks packaged native libraries before uploading the downloadable APK. Trusted release-branch builds update the existing Appetize preview. See the workflow summary for its link.
