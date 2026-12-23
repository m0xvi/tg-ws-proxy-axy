#!/bin/sh
set -eu

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
MANIFEST_PATH="$ROOT_DIR/Cargo.toml"
BUILD_DIR="${BUILD_DIR:-$ROOT_DIR/.build/ffi-smoke}"

export PATH="$HOME/.cargo/bin:$PATH"

mkdir -p "$BUILD_DIR"

run_logged() {
  name="$1"
  shift
  log_file="$BUILD_DIR/$name.log"
  if "$@" >"$log_file" 2>&1; then
    cat "$log_file"
    return 0
  else
    status=$?
    cat "$log_file" >&2
    echo "::error title=FFI smoke failure::$name exited with status $status"
    while IFS= read -r line; do
      [ -n "$line" ] && echo "::error title=$name::$line"
    done < "$log_file"
    exit "$status"
  fi
}

run_logged cargo-build env "CARGO_TARGET_DIR=$BUILD_DIR/target" cargo rustc \
  --manifest-path "$MANIFEST_PATH" \
  --lib \
  --release \
  -- \
  --crate-type=staticlib

LIBRARY_PATH="$BUILD_DIR/target/release/libtgwsproxy.a"
if [ ! -f "$LIBRARY_PATH" ]; then
  LIBRARY_PATH="$(find "$BUILD_DIR/target/release" -type f -name 'libtgwsproxy*.a' -print -quit)"
fi

if [ -z "$LIBRARY_PATH" ] || [ ! -f "$LIBRARY_PATH" ]; then
  echo "::error title=FFI smoke failure::Cargo completed but no libtgwsproxy static archive was found."
  find "$BUILD_DIR/target/release" -maxdepth 3 -type f -print >&2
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
run_logged c-build cc -o "$BUILD_DIR/ffi_smoke" "$ROOT_DIR/tests/ffi_smoke.c" "$LIBRARY_PATH" $SYSTEM_LIBS
run_logged ffi-test "$BUILD_DIR/ffi_smoke"
echo "FFI smoke test passed"
