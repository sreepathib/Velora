# Working on Velora

Velora targets Android API 26+ on arm64-v8a and armeabi-v7a. Preserve Git history and the independent offline library. The official repository is sreepathib/Velora.

- Rust owns SQLite, local metadata and queue policy. The Kotlin innertube module owns online provider requests, catalog parsing and direct stream selection. The Android app owns Compose, MediaStore permissions, connectivity state and Media3 playback. Generate UniFFI bindings under app/build/.
- YouTube Music is the sole online provider. Follow ArchiveTune's InnerTube architecture and preserve the separation between metadata browsing and playback resolution. Keep requests user initiated and bounded. Honor provider access restrictions. Flag limitations before changing this architecture.
- Review licensing before copying upstream code or assets. Record reference revisions and attribution in THIRD_PARTY_NOTICES.md. Provider access requires separate authorization.
- Run scripts/setup-dev.sh and scripts/verify-dev.sh. Keep credentials, generated binaries, caches and signing keys out of Git. Report actual device, live provider, data-use and performance checks separately from fixture tests.
