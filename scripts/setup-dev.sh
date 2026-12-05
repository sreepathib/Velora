#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
npm --prefix morideobfuscator/javascript ci --no-audit --no-fund
npm --prefix morideobfuscator/javascript run bundle
