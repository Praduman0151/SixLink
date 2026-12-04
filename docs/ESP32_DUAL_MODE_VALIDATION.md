# ESP32 Dual-Mode Validation (Phase Two)

**Date:** 2026-12-04  
**Branch:** `feat/ds3-esp32-ble-validation` (no merge, no release)  
**Baseline:** `main@43dfa55` (SixLink v1.0.0)  
**Scope:** Validation evidence only. No USB DS3/Shizuku/PC relay behavior changes. No version bump.

## Status summary

| Item | Status |
|---|---|
| HID report packing | **Verified by static layout analysis + host tests/vectors.** Descriptor unchanged. |
| Mapping logic | **Host-tested** via extracted `firmware/esp32-bridge/main/sixlink_mapping.h`; firmware Unity/on-target tests still pending. |
| Firmware build | **Not executed in this environment** (no ESP-IDF). CI workflow configured; not proof of successful build. |
| Pinned dependency SHAs | Bluepad32 and BTstack SHAs recorded; ESP-IDF exact version TBD at actual build. |
| Bluetooth init/ownership audit | Source-audited against pinned Bluepad32 `d49ff7a`; coexistence **runtime-unverified**. |
| Hardware validation | **Not performed.** No hardware success claims. |

## 1) HID report packing — verified (no descriptor change)

### Descriptor vs struct

`firmware/esp32-bridge/main/sixlink_platform.c:sixlink_hid_report_map[]` (Report ID 1, Game Pad, 13-byte payload) matches `firmware/esp32-bridge/main/sixlink_bridge.h`:

```c
typedef struct __attribute__((packed)) {
    int16_t left_x;   // 0
    int16_t left_y;   // 2
    uint8_t l2;       // 4
    int16_t right_x;  // 5
    int16_t right_y;  // 7
    uint8_t r2;       // 9
    uint8_t hat;      // 10 (low nibble used)
    uint16_t buttons; // 11 (LE)
} sixlink_hid_report_t; // sizeof == 13
```

HID report fields are packed LSB-first within bytes. Descriptor yields:

| Byte | Bits | HID field | Struct field |
|---:|---:|---|---|
| 0-1 | 0-15 | X, 16, Data/Var/Abs | `left_x` LE |
| 2-3 | 16-31 | Y, 16, Data/Var/Abs | `left_y` LE |
| 4 | 32-39 | Z/L2, 8, Data/Var/Abs | `l2` |
| 5-6 | 40-55 | Rx, 16, Data/Var/Abs | `right_x` LE |
| 7-8 | 56-71 | Ry, 16, Data/Var/Abs | `right_y` LE |
| 9 | 72-79 | Rz/R2, 8, Data/Var/Abs | `r2` |
| 10 | 80-83 | Hat, 4, Data/Var/Abs/Null, Logical 0..7 | `hat & 0x0F` |
| 10 | 84-87 | Const, 4, Const/Var/Abs | `hat >> 4 == 0` for 0..8 |
| 11-12 | 88-103 | Buttons 1..16, Data/Var/Abs | `buttons` LE |

**Why correct:** hat is 4 bits + 4 const bits in byte 10; firmware stores hat as `uint8_t` with values 0..8, so high nibble stays 0 and does not violate const padding. Buttons start at byte 11 bit 0, matching LE `uint16_t`. Total 104 bits = 13 bytes. Android-side `Xbox360HidDescriptor.bytes` is byte-identical to the ESP32 descriptor.

### Test vectors

- JSON: `docs/ESP32_HID_REPORT_TEST_VECTORS.json` (33 vectors)
- Doc: `docs/ESP32_HID_REPORT_TEST_VECTORS.md`
- Host check: `python3 tools/validate_hid_report_vectors.py` → `ok 33 vectors`
- Host C layout check: `clang -Wall -Wextra -Werror -o /tmp/test_hid_report tools/test_hid_report.c && /tmp/test_hid_report` → `ok`
- Host mapping check: `clang -Wall -Wextra -Werror -I tools/host_stubs -I firmware/esp32-bridge/main -o /tmp/test_sixlink_mapping tools/test_sixlink_mapping.c && /tmp/test_sixlink_mapping` → `ok`

Covers neutral; 8 D-pad directions + neutral; all 16 button bits individually; all-buttons; stick min/max/mixed; trigger min/max/mid. Axes LE signed 16-bit; triggers unsigned 8-bit.

## 2) Reproducible build

| Component | Repo | Pinned SHA | Evidence |
|---|---|---|---|
| Bluepad32 | `ricardoquesada/bluepad32` | `d49ff7afb30ea29317d913b1fdea4434515cfe6e` | recorded 2026-12-04 (`git ls-remote`) |
| BTstack (Bluepad32 submodule) | `bluekitchen/btstack` | `9edb5d82ea6ec4466a393415d65030929330acdf` | Bluepad32 gitlink at pinned commit |
| ESP-IDF | Espressif | **TBD at actual build** | README says v5.x; CI workflow candidate `v5.3.2` configured, must be confirmed |

Procedure: `docs/ESP32_BUILD_REPRO.md`.  
CI: `.github/workflows/firmware-esp32-build.yml` — **configured, not executed in this environment**. No local ESP-IDF build, no GATT compile artifact, no `idf.py size` report.

## 3) Bluetooth initialization / ownership audit (pinned Bluepad32 `d49ff7a`)

### Initialization sequence

```text
app_main (main.c)
  -> btstack_stdio_init() [optional]
  -> btstack_init()                          # BTstack/port controller+HCI init
  -> uni_platform_set_custom(get_sixlink_platform())
  -> uni_init(0,NULL)
       -> uni_property_init/platform_init/hid_device_setup
       -> uni_bt_setup()
            -> btstack L2CAP/SM/SDP setup
            -> register uni_bt_packet_handler on HCI
            -> uni_bt_bredr_setup()/uni_bt_le_setup() [if enabled]
            -> hci_power_control(HCI_POWER_ON)
       -> uni_bt_allowlist_init/virtual_device_init/console/balance_board
  -> btstack_run_loop_execute()

HCI_STATE_WORKING (uni_bt_setup_packet_handler)
  -> setup commands (simple pairing mode, event filter)
  -> SETUP_STATE_READY, store local BD addr
  -> platform->on_init_complete()            # SixLink
       -> uni_bt_service_set_enabled(false)
       -> uni_bt_allow_incoming_connections(true)
       -> uni_bt_start_scanning_and_autoconnect_unsafe()
       -> uni_bt_get_local_bd_addr_safe()
       -> sm_set_io_capabilities(NO_INPUT_NO_OUTPUT)
       -> sm_set_authentication_requirements(SC|BONDING)
       -> att_server_init(profile_data, NULL, NULL)      # SixLink HOGP GATT
       -> battery_service_server_init(last_battery_pct)
       -> hids_device_init(0, report_map, sizeof(report_map))
       -> register HCI/L2CAP/HIDS packet handlers (additive)
       -> start_ble_advertising(local_addr)
  -> if BLE enabled && uni_bt_service_is_enabled(): uni_bt_service_init()
     (skipped because SixLink disabled service)
```

### Ownership/conflict checks

| Check | Result | Evidence |
|---|---|---|
| Controller/HCI init once | **Likely once**. BTstack init in `main.c`; `hci_power_control` only in `uni_bt_setup`. | `main.c`, `uni_bt_setup.c` |
| Bluepad32 Classic host operational | Intended. SixLink is custom platform; enables incoming BR/EDR, scanning/autoconnect, receives platform callbacks. | `sixlink_platform.c`, `uni_bt.c` |
| SixLink ATT/HOGP vs Bluepad32 config service | **Design-mitigated, runtime-unverified.** SixLink disables Bluepad32 BLE service; Bluepad32 setup only calls `uni_bt_service_init()` when service enabled. SixLink then owns `att_server_init` with its own `profile_data` (HOGP) and NULL read/write callbacks. | `uni_bt_setup.c`, `uni_bt_service.c`, `sixlink_platform.c` |
| BLE advertising during DS3 Classic hosting | **Possible in config, not proven.** BTDM dual mode enabled in `sdkconfig.defaults.esp32`. No simultaneous runtime trace. | `sdkconfig.defaults.esp32` |
| HCI/L2CAP handlers replacing upstream | **Additive.** Uses `hci_add_event_handler`, `l2cap_add_event_handler`, `hids_device_register_packet_handler`. | `sixlink_platform.c` |

## 4) Firmware-level tests

**Added/run (host, no ESP-IDF):**
- `tools/test_hid_report.c` — struct size, neutral/min/max bytes, hat high nibble zero, button bit LE ordering.
- `tools/test_sixlink_mapping.c` — DS3->HID mapping, axis/trigger scaling, hat 8 directions+neutral, button bit mapping, neutral report. Uses `tools/host_stubs/` for Bluepad32 types.
- `tools/validate_hid_report_vectors.py` + `docs/ESP32_HID_REPORT_TEST_VECTORS.json` — 33 vectors.
- Small refactor: extracted mapping to `firmware/esp32-bridge/main/sixlink_mapping.h` for testability; behavior preserved.

**Not run (needs ESP-IDF/Unity/on-target):** full firmware component tests, BTstack callback integration, invalid report handling, disconnect cleanup through real HIDS path. These remain required before claiming firmware validation complete.

## 5) Hardware test gate (not executed)

| Gate | Target | Status |
|---|---|---|
| Board | Original ESP32-WROOM-32 | Pending |
| Controller | Genuine DS3 | Pending |
| Phone | OnePlus Nord 5, Android 16 | Pending |
| USB pairing | DS3 -> phone USB OTG -> SixLink 0xF5 write | Pending |
| DS3 Classic reconnect | PS button reconnect to ESP32 BD_ADDR | Pending |
| BLE HID advertising | `SixLink-Bridge` visible, manufacturer data contains classic BD_ADDR | Pending |
| Android pairing | Bond Just Works, stable | Pending |
| InputManager registration | `dumpsys input` shows gamepad; record VID/PID/name/sources | Pending |
| Real game input | Sticks, hat, 16 buttons, L2/R2 analog | Pending |
| 30-min session | No disconnect, no stuck inputs, no crash | Pending |
| Disconnect/reconnect | BLE off/on, DS3 off/on, ESP32 reset; neutral report on disconnect | Pending |

**No hardware success claims until logs and observations exist.**

## 6) Remaining blockers

1. No ESP-IDF build in this env; CI workflow unexecuted. No firmware size report.
2. ESP-IDF exact version not pinned to a tested value (candidate `v5.3.2` in workflow).
3. Dual-mode runtime coexistence unproven (Bluepad32 Classic host + SixLink ATT/HOGP peripheral).
4. `hids.gatt` template import includes extra report IDs/boot characteristics not used by this custom single-report gamepad map; Android tolerance unverified.
5. No hardware logs for Nord 5 / ESP32-WROOM-32 / genuine DS3.
6. Firmware Unity/on-target tests for mapping/cleanup/invalid report handling not added.

## Files in this milestone

- `docs/ESP32_DUAL_MODE_VALIDATION.md` (updated)
- `docs/ESP32_BUILD_REPRO.md`
- `docs/ESP32_HID_REPORT_TEST_VECTORS.md`
- `docs/ESP32_HID_REPORT_TEST_VECTORS.json`
- `.github/workflows/firmware-esp32-build.yml` (configured)
- `tools/validate_hid_report_vectors.py`
- `tools/test_hid_report.c`
- `tools/test_sixlink_mapping.c`
- `tools/host_stubs/uni_gamepad.h`, `tools/host_stubs/uni.h`, `tools/host_stubs/sixlink_bridge.h`
- `firmware/esp32-bridge/main/sixlink_mapping.h` (behavior-preserving extraction for tests)
- `firmware/esp32-bridge/main/sixlink_platform.c` (uses extracted mapping)

No existing SixLink app/USB/Shizuku/PC relay code changed.
