# ESP32 HID Report Test Vectors

Generated from the current `sixlink_hid_report_t` layout (`<hhBhhBBH>`, 13 bytes, Report ID 1 sent separately by BTstack HIDS).

Machine-readable vectors: `docs/ESP32_HID_REPORT_TEST_VECTORS.json`.

## Layout proof

Descriptor field order (after Report ID 1, inside Physical collection):

| Byte offset | Bit offset | Size | HID field | Struct field |
|---:|---:|---:|---|---|
| 0 | 0 | 16 | X, Data/Var/Abs | `int16_t left_x` LE |
| 2 | 16 | 16 | Y, Data/Var/Abs | `int16_t left_y` LE |
| 4 | 32 | 8 | Z (L2), Data/Var/Abs | `uint8_t l2` |
| 5 | 40 | 16 | Rx, Data/Var/Abs | `int16_t right_x` LE |
| 7 | 56 | 16 | Ry, Data/Var/Abs | `int16_t right_y` LE |
| 9 | 72 | 8 | Rz (R2), Data/Var/Abs | `uint8_t r2` |
| 10 | 80 | 4 | Hat switch, Data/Var/Abs/Null, Logical 0..7 | `uint8_t hat` low nibble |
| 10 | 84 | 4 | Constant padding, Const/Var/Abs | `uint8_t hat` high nibble (0 for hat 0..8) |
| 11 | 88 | 16 | Buttons 1..16, Data/Var/Abs | `uint16_t buttons` LE |

Total: 104 bits = 13 bytes. The packed struct `<hhBhhBBH>` has the same size and byte offsets. Hat values 0..8 keep the high nibble zero, so the full-byte `hat` field does not violate the 4-bit const padding for the neutral/null value 8 or valid directions 0..7.

## Vectors

See JSON for full list. Key vectors:

- `neutral`: all axes 0, triggers 0, hat 8, buttons 0 -> `00000000000000000000080000`
- `sticks-min`: -32768 on all axes -> `00800080000080008000080000`
- `sticks-max`: 32767 on all axes -> `ff7fff7fff7fff7fff080000`
- `triggers-max`: L2=255,R2=255 -> `00000000ff00000000ff080000`
- `dpad-up`: hat 0 -> `00000000000000000000000000`
- `button-0-A`: bit 0 set -> `00000000000000000000080100` (LE uint16 0x0001)

## Verification

Run `python3 tools/validate_hid_report_vectors.py` (host, no ESP-IDF required).
