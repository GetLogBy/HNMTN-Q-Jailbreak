#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ZIG="${ZIG:-zig}"
LIBDIR="${LIBDIR:-}"
SRC="${SRC:-$ROOT/exploit/timer_honor_x70.c}"
OUT="${1:-$ROOT/app/src/main/assets/payload/timer_honor_x70}"

if ! command -v "$ZIG" >/dev/null 2>&1; then
  echo "zig not found: $ZIG" >&2
  exit 1
fi
if [ ! -f "$SRC" ]; then
  echo "source not found: $SRC" >&2
  exit 1
fi

mkdir -p "$(dirname "$OUT")"
if [ -n "$LIBDIR" ]; then
  LD_LIBRARY_PATH="$LIBDIR${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}" \
    "$ZIG" cc -target aarch64-linux-musl -static -O2 -pthread -o "$OUT" "$SRC"
else
  "$ZIG" cc -target aarch64-linux-musl -static -O2 -pthread -o "$OUT" "$SRC"
fi

file "$OUT"
readelf -h "$OUT" | grep -E 'Class|Machine|Type'
if readelf -l "$OUT" | grep -q 'INTERP'; then
  echo "unexpected dynamic INTERP segment" >&2
  exit 1
fi
sha256sum "$OUT"
