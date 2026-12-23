#!/bin/sh
set -eu

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
MANIFEST_PATH="$ROOT_DIR/Cargo.toml"
BUILD_DIR="${BUILD_DIR:-$ROOT_DIR/.build/ffi-smoke}"

export PATH="$HOME/.cargo/bin:$PATH"

mkdir -p "$BUILD_DIR"

CARGO_TARGET_DIR="$BUILD_DIR/target" cargo rustc \
  --manifest-path "$MANIFEST_PATH" \
  --lib \
  --release \
  -- \
  --crate-type=staticlib

LIBRARY_PATH="$BUILD_DIR/target/release/libtgwsproxy.a"
if [ ! -f "$LIBRARY_PATH" ]; then
  LIBRARY_PATH="$BUILD_DIR/target/release/deps/libtgwsproxy.a"
fi

if [ ! -f "$LIBRARY_PATH" ]; then
  echo "Cargo completed but libtgwsproxy.a was not found." >&2
  exit 1
fi

case "$(uname -s)" in
  Darwin)
    SYSTEM_LIBS="-framework CoreFoundation -framework Security -framework SystemConfiguration -lc++"
    ;;
  *)
    SYSTEM_LIBS="-lpthread -ldl -lm"
    ;;
esac

# shellcheck disable=SC2086
cc -o "$BUILD_DIR/ffi_smoke" "$ROOT_DIR/tests/ffi_smoke.c" "$LIBRARY_PATH" $SYSTEM_LIBS

SMOKE_LOG="$BUILD_DIR/ffi-smoke.log"
set +e
"$BUILD_DIR/ffi_smoke" >"$SMOKE_LOG" 2>&1
SMOKE_STATUS=$?
set -e
cat "$SMOKE_LOG"
if [ "$SMOKE_STATUS" -ne 0 ]; then
  while IFS= read -r line; do
    [ -n "$line" ] && echo "::error title=FFI smoke failure::$line"
  done < "$SMOKE_LOG"
  echo "FFI smoke binary exited with status $SMOKE_STATUS" >&2
  exit "$SMOKE_STATUS"
fi
echo "FFI smoke test passed"
