# ESP32 GATT / HID Compatibility Audit

**Date:** 2026-12-04  
**Source:** `firmware/esp32-bridge/main/sixlink_hogp.gatt` + imported BTstack templates `hids.gatt`, `battery_service.gatt` (BTstack SHA `9edb5d82ea6ec4466a393415d65030929330acdf` as pinned by Bluepad32 `d49ff7a`).  
**Generated with:** `python3 .../compile_gatt.py -I <bp32-external-btstack-gatt> sixlink_hogp.gatt` (local snapshot; PyCryptodome unavailable so GATT DB hash used random placeholder warning only, not a DB content change).

## Generated DB contents

| Service | Characteristic / Descriptor | Properties | Notes |
|---|---|---|---|
| GAP 0x1800 | Device Name 0x2A00 | READ | "SixLink-Bridge" |
| GAP 0x1800 | Appearance 0x2A01 | READ | 0x03C4 Gamepad |
| Battery 0x180F | Battery Level 0x2A19 + CCC | READ, NOTIFY, DYNAMIC | Used by `battery_service_server_init/set_battery_value`. |
| Device Info 0x180A | Manufacturer Name 0x2A29 | READ | "SixLink" |
| Device Info 0x180A | Model Number 0x2A24 | READ | "ESP32-DS3-Bridge" |
| Device Info 0x180A | PnP ID 0x2A50 | READ | `02 5E 04 8E 02 10 01` (USB, 045E:028E, v1.10) |
| HID 0x1812 | Protocol Mode 0x2A4E | READ, WRITE_WITHOUT_RESPONSE, DYNAMIC | **Unused by SixLink code**; present from BTstack `hids.gatt` template. |
| HID 0x1812 | Report Input 1 (0x2A4D) + Report Ref 1,1 + CCC | READ, WRITE, NOTIFY, DYNAMIC, ENC_KEY_SIZE_16 | **Used.** Main gamepad report. |
| HID 0x1812 | Report Output 2 (0x2A4D) + Report Ref 2,2 | READ, WRITE, WRITE_WITHOUT_RESPONSE, DYNAMIC, ENC_KEY_SIZE_16 | **Unused.** No rumble/LED output handling in SixLink. |
| HID 0x1812 | Report Feature 3 (0x2A4D) + Report Ref 3,3 | READ, WRITE, DYNAMIC, ENC_KEY_SIZE_16 | **Unused.** |
| HID 0x1812 | Report Map 0x2A4B | READ, DYNAMIC | **Used.** 115-byte Xbox360-style map. |
| HID 0x1812 | Boot Keyboard Input 0x2A22 + CCC | READ, WRITE, NOTIFY, DYNAMIC | **Unused.** |
| HID 0x1812 | Boot Keyboard Output 0x2A32 | READ, WRITE, WRITE_WITHOUT_RESPONSE, DYNAMIC | **Unused.** |
| HID 0x1812 | Boot Mouse Input 0x2A33 + CCC | READ, WRITE, NOTIFY, DYNAMIC | **Unused.** |
| HID 0x1812 | HID Information 0x2A4A | READ | bcdHID 1.01, country 0, flags 0x02 (normally connectable). |
| HID 0x1812 | HID Control Point 0x2A4C | WRITE_WITHOUT_RESPONSE, DYNAMIC | **Template present.** SixLink does not implement suspend/exit-suspend behavior. |

## Compatibility assessment

- **Required for this design:** HID service, Report Map, Input Report 1 + Report Reference 1/Input + CCC, HID Information, PnP ID 045E:028E, Battery (useful), GAP appearance/name.
- **Potentially harmless unused extras:** Protocol Mode, Output Report 2, Feature Report 3, Boot Keyboard/Mouse, HID Control Point. Standard HOGP hosts may ignore them; Android InputManager generally focuses on report descriptor/report input and device identity.
- **Risk:** Android or specific games may be picky about extra boot/protocol/report characteristics on a gamepad; this is **unproven**. BTstack `hids_device` also expects its standard GATT layout; removing template chars could diverge from library assumptions.
- **Decision:** **Do not remove unused characteristics without evidence.** Validate on OnePlus Nord 5 Android 16 with `dumpsys input`, logcat, and real game. If incompatibility is observed, capture GATT/HID logs then test a minimal HID service variant in a separate change.

## Security/bonding

SixLink sets `sm_set_io_capabilities(IO_CAPABILITY_NO_INPUT_NO_OUTPUT)` and `sm_set_authentication_requirements(SM_AUTHREQ_SECURE_CONNECTION | SM_AUTHREQ_BONDING)` in `sixlink_platform.c:on_init_complete`. L2CAP event handler also negotiates security for dedicated bonding if needed. Pairing mode is Just Works; acceptable for local gamepad, but no MITM protection.
