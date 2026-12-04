#!/usr/bin/env python3
import json, struct, sys, pathlib
root = pathlib.Path(__file__).resolve().parents[1]
vec_path = root / 'docs' / 'ESP32_HID_REPORT_TEST_VECTORS.json'
data = json.loads(vec_path.read_text())
fmt = data['format']
assert struct.calcsize(fmt) == data['payload_bytes'] == 13
for v in data['vectors']:
    f = v['fields']
    b = struct.pack(fmt, f['lx'], f['ly'], f['l2'], f['rx'], f['ry'], f['r2'], f['hat'], f['buttons'])
    assert b.hex() == v['hex'], v['name']
    # hat high nibble must be 0 for valid hat values 0-8
    assert f['hat'] in range(0, 9)
    assert (b[10] >> 4) == 0, v['name']
    # buttons at bytes 11-12 LE
    assert b[11] == (f['buttons'] & 0xFF)
    assert b[12] == ((f['buttons'] >> 8) & 0xFF)
print(f"ok {len(data['vectors'])} vectors")
