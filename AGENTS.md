# Working on Velora

Velora v1 uses ArchiveTune’s Android application architecture, with Android API 26 as the mobile minimum. Retain the upstream provider integrations subject to their access requirements. Preserve normal guest access and stop on explicit access denials. Preserve attribution and the independent Velora offline Rust library. Rust migration is deferred.

Export external source revisions with git archive, including pinned submodules separately. Keep upstream Git metadata, signing keys, credentials, caches and generated build outputs out of Git. Build through GitHub Actions with scripts/setup-dev.sh and scripts/verify-dev.sh. Report emulator, device, live playback, data-use and performance checks separately.
