#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="$PWD/app/build/generated/uniffi"
cargo build --locked --lib
cargo run --locked --features bindgen --bin generate-bindings -- generate \
  --library "${CARGO_TARGET_DIR:-target}/debug/libvelora_native.so" --language kotlin --out-dir "$out" --no-format
