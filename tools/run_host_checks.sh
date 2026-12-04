#!/bin/sh
set -eu
tmp="${TMPDIR:-/data/user/0/ai.antigem/files/usr/tmp/opencode}"
mkdir -p "$tmp"

echo "== HID report vector validation =="
python3 tools/validate_hid_report_vectors.py

echo "== C HID report test =="
clang -Wall -Wextra -Werror -o "$tmp/sixlink-test-hid" tools/test_hid_report.c
"$tmp/sixlink-test-hid"

echo "== C mapping test =="
clang -Wall -Wextra -Werror -I tools/host_stubs -I firmware/esp32-bridge/main -o "$tmp/sixlink-test-mapping" tools/test_sixlink_mapping.c
"$tmp/sixlink-test-mapping"

echo "== GATT generation =="
sh tools/check_gatt.sh
