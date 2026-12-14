#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
"$ROOT/build.sh"
cd "$ROOT"
java -cp "$ROOT/out/production/Interpreter Test2" RunTests
