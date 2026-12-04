# Working on Velora

Velora targets Android API 24+ on arm64-v8a and armeabi-v7a. Preserve Git history and the independent offline library. The official repository is sreepathib/Velora.

- For v1, Rust retains the existing offline SQLite library, metadata and queue policy. Kotlin owns the ported Compose UI, MediaStore permissions, provider requests, catalog parsing, stream selection and the Media3 playback service. Generate UniFFI bindings under app/build/.
- YouTube Music is the sole online provider. Follow ArchiveTune's InnerTube architecture and preserve the separation between metadata browsing and playback resolution. Keep requests user initiated and bounded. Honor provider access restrictions. Flag limitations before changing this architecture.
- Review licensing before copying upstream code or assets. Record reference revisions and attribution in THIRD_PARTY_NOTICES.md. Provider access requires separate authorization.
- Run scripts/setup-dev.sh and scripts/verify-dev.sh. Keep credentials, generated binaries, caches and signing keys out of Git. Report actual device, live provider, data-use and performance checks separately from fixture tests.
