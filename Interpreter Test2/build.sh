#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
OUT="$ROOT/out/production/Interpreter Test2"
mkdir -p "$OUT"
javac -encoding UTF-8 -d "$OUT" $(find "$ROOT/src" -name '*.java')
echo "Built classes in $OUT"