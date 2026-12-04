#!/bin/sh
set -eu
tmp="${TMPDIR:-/data/user/0/ai.antigem/files/usr/tmp/opencode}"
mkdir -p "$tmp"
out="$tmp/sixlink_hogp.generated.h"

if [ -z "${BLUEPAD32_ROOT:-}" ]; then
  echo "SKIP: BLUEPAD32_ROOT not set; GATT generation requires pinned Bluepad32+BTstack checkout" >&2
  exit 0
fi
compiler="$BLUEPAD32_ROOT/external/btstack/tool/compile_gatt.py"
if [ ! -f "$compiler" ]; then
  compiler="$(find "$BLUEPAD32_ROOT/external/btstack -name compile_gatt.py | head -n 1 || true)"
fi
if [ -z "$compiler" ] || [ ! -f "$compiler" ]; then
  echo "ERROR: compile_gatt.py not found under BLUEPAD32_ROOT=$BLUEPAD32_ROOT" >&2
  exit 1
fi
python3 "$compiler" "$PWD/firmware/esp32-bridge/main/sixlink_hogp.gatt" "$out"
test -f "$out"
grep -q "ATT_CHARACTERISTIC_ORG_BLUETOOTH_CHARACTERISTIC_REPORT_01_VALUE_HANDLE" "$out"
echo "ok gatt -> $out"
