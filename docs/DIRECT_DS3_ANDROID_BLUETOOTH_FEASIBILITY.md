# Direct DualShock 3 → Android Bluetooth Feasibility Report

**Date:** 2026-12-04
**Branch:** `feat/ds3-esp32-ble-validation` (no merge, no release)
**Target:** Genuine Sony DualShock 3 (PS3 Sixaxis, `054C:0268`) → **OnePlus Nord 5 (Android 16 / API 36)**
**Constraint:** **No Root, No Shizuku, No ESP32, No Additional Hardware**
**Scope:** Technical feasibility & public Android API analysis only. No speculative workarounds, no hidden APIs, no changes to USB/Shizuku or PC Wi-Fi relay.

---

## Executive Verdict

**OVERALL VERDICT: FAIL** (not feasible with public Android APIs and no root/additional hardware).

A genuine Sony DualShock 3 **cannot** reliably or programmatically connect directly over Bluetooth Classic to an unrooted OnePlus Nord 5 (Android 16) without root or external bridge hardware, for three independent, structural reasons:

1. **Android blocks programmatic local Bluetooth MAC discovery (`02:00:00:00:00:00`)** for `0xF5` pairing.
2. **DualShock 3 uses an unbonded incoming L2CAP (`PSM 0x0011` / `0x0013`) handshake** with no standard Bluetooth link-key pairing, which Android's Bluetooth Classic HID Host (`bta_hh`) rejects by design.
3. **Android provides no public API** to act as a Bluetooth Classic HID Host (`BluetoothHidHost` is `@SystemApi` + `BLUETOOTH_PRIVILEGED`) or to open Classic BR/EDR L2CAP server sockets on `PSM 0x0011`/`0x0013` (`listenUsingL2capChannel()` is BLE CoC only).

---

## PASS / FAIL / UNKNOWN Assessment Matrix

| Requirement / Mechanism | Verdict | Technical Reason |
|---|---|---|
| Read phone's Classic `BD_ADDR` in app for `0xF5` pairing | **FAIL** | `BluetoothAdapter.getAddress()` returns `02:00:00:00:00:00` on API 23–36; `LOCAL_MAC_ADDRESS` is signature/privileged-only. (Manual copy from Android Settings is possible, but does not solve L2CAP rejection.) |
| Write `0xF5` host `BD_ADDR` to DS3 over USB-OTG | **PASS** | Already implemented and verified in `core-usb-ds3` (`Ds3ControlCommands` / `Ds3UsbRepository`). Only tells DS3 which host address to page; does not create a Bluetooth link key. |
| Custom app-level Classic L2CAP HID Host (`PSM 0x0011`/`0x0013`) | **FAIL** | Public `listenUsingL2capChannel()` is BLE LE CoC only (dynamic PSM `0x0080–0x00FF`). No public Classic L2CAP socket API exists in Android SDK. |
| Programmatic `BluetoothHidHost` profile control | **FAIL** | `BluetoothHidHost` is `@hide` / `@SystemApi` and requires `android.permission.BLUETOOTH_PRIVILEGED` (signature/system apps only). |
| Public runtime permissions (`BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`) | **PASS** *(insufficient)* | Grantable by user on Android 12–16, but only authorize RFCOMM, BLE GATT, and BLE CoC—not Classic HID Host or `LOCAL_MAC_ADDRESS`. |
| Stock Android `bta_hh` accepting unbonded DS3 after manual `0xF5` | **FAIL (by AOSP design) / UNKNOWN (untested on Nord 5)** | AOSP Fluoride/GD `bta_hh` drops unauthenticated/unbonded incoming Classic HID L2CAP (`0x0011`/`0x0013`) connections. Not physically tested on this specific OnePlus Nord 5 Android 16 build. |
| Existing SixLink no-ESP32 paths (USB-OTG + Shizuku, PC Wi-Fi Relay) | **PASS** | Preserved intact; neither requires ESP32 hardware. |

---

## 1. DS3 `0xF5` Host-Address Pairing Analysis

A genuine Sony DualShock 3 does **not** use standard Bluetooth Classic discovery + PIN/SSP (Secure Simple Pairing) link-key negotiation:

1. Over USB, a host sends **HID Feature Report `0xF5`** containing a 6-byte Classic Bluetooth `BD_ADDR` (implemented in SixLink's `core-usb-ds3`).
2. When unplugged and the **PS button** is pressed, the DS3 pages that stored `BD_ADDR` directly and opens L2CAP channels **`PSM 0x0011`** (HID Control) and **`PSM 0x0013`** (HID Interrupt).
3. **Why `0xF5` alone is insufficient on Android:**
   - **MAC address privacy restriction:** Since Android 6.0 (API 23) through Android 16 (API 36), `BluetoothAdapter.getDefaultAdapter().getAddress()` returns the constant `02:00:00:00:00:00` to all third-party apps. Obtaining the real address requires `android.permission.LOCAL_MAC_ADDRESS`, which is restricted to system/signature apps.
   - **No link key is created:** Even if a user manually reads the phone's Bluetooth MAC from **Settings → About phone** and writes it to the DS3 via SixLink's USB `0xF5` writer, the Android Bluetooth stack has **no bond record or link key** for the DS3's `BD_ADDR`.

---

## 2. Android Bluetooth Classic HID Host (`bta_hh`) & L2CAP Limitations

- **AOSP HID Host Security Model:** Android's Bluetooth Classic HID Host (`bta_hh` / `btif_hh` in AOSP Bluetooth) enforces bonding/encryption for HID peripherals. When an unbonded DS3 initiates an incoming L2CAP connection to `PSM 0x0011` and `PSM 0x0013` without a stored link key or standard SSP/PIN pairing, the OS stack rejects or drops the connection (symptom: all 4 DS3 LEDs blink briefly and turn off).
- **Why Linux/BlueZ works where stock Android does not:** Desktop Linux (`bluez` `sixaxis` plugin) and Bluepad32 explicitly include custom out-of-band DS3 pairing/whitelist hooks that accept the DS3's unbonded incoming `0x0011`/`0x0013` connection after `0xF5` MAC registration. Stock AOSP does not ship this exception for unbonded DS3 controllers.
- **Why legacy Android apps required Root:** Historical tools (e.g., *Sixaxis Controller*) required `root` to bypass Android's `com.android.bluetooth` daemon and bind raw privileged L2CAP sockets on `PSM 0x0011`/`0x0013` directly.

---

## 3. Public Android APIs & Permissions Audit (Android 10–16 / API 29–36)

| API / Permission | Availability to Normal App | Relevant Capability & Limitation |
|---|---|---|
| `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` (API 31+) | Public runtime permissions | Grants BLE scan/GATT/CoC and Classic RFCOMM/bonded profile queries. Does **not** expose `LOCAL_MAC_ADDRESS` or Classic HID Host control. |
| `BluetoothAdapter.listenUsingL2capChannel()` (API 29+) | Public API | **BLE LE CoC only** with dynamically assigned PSM (`0x0080–0x00FF`). Cannot bind Classic BR/EDR L2CAP `PSM 0x0011` or `0x0013`. |
| `BluetoothAdapter.listenUsingRfcommWithServiceRecord()` | Public API | Classic **RFCOMM** only; DS3 uses **L2CAP** HID (`0x0011`/`0x0013`), not RFCOMM. |
| `BluetoothHidDevice` (API 28+) | Public API | Makes Android act **as a Bluetooth HID peripheral** (e.g., phone pretending to be a keyboard/gamepad for a PC), not as a host receiving a DS3. |
| `BluetoothHidHost` | `@hide` / `@SystemApi` | Controls Classic HID Host connections; requires `BLUETOOTH_PRIVILEGED` (signature/system-only). |
| `android.permission.LOCAL_MAC_ADDRESS` | Signature / Privileged | Required to read real local `BD_ADDR`; denied to normal/Play Store apps. |

---

## 4. Device-Specific Note: OnePlus Nord 5 (Android 16)

- By AOSP design, stock Android 16 (API 36) enforces all restrictions above (`02:00:00:00:00:00` local MAC, `BLUETOOTH_PRIVILEGED` guard on `BluetoothHidHost`, BLE-only `listenUsingL2capChannel()`, and bonded `bta_hh` enforcement).
- **Physical verification status:** An actual manual `0xF5` (using Settings Bluetooth MAC) + PS-button test on this specific OnePlus Nord 5 OxygenOS / Android 16 build has **not** been executed in this session, so OxygenOS-specific `bta_hh` quirks remain **UNKNOWN** until tested manually with `adb shell dumpsys bluetooth_manager` and `dumpsys input`. However, even in the unlikely event an OEM ROM accepted an unbonded DS3 at the OS level, a third-party app still **cannot** programmatically read the phone's `BD_ADDR` or manage the Classic HID Host connection via public APIs.

---

## 5. Practical Paths Forward Without ESP32 Hardware

Per updated project priorities (no ESP32 hardware requirement):

1. **USB-OTG + Shizuku `/dev/uhid` (Already Working):** Full zero-hardware-purchase wired DualShock 3 (and ShanWan/Gasia clone) support via SixLink's existing USB driver + Shizuku Xbox 360 virtual gamepad.
2. **PC Wi-Fi Relay (Already Working):** Wireless DualShock 3 via an existing Windows/Linux PC (`tools/pc-relay/sixlink_pc_relay.py` → UDP `26761` `SLK1` → SixLink `/dev/uhid`), requiring no ESP32.
3. **Optional Manual Diagnostic Check (Low Effort, No Code Risk):** If desired later, manually copy the Nord 5 Bluetooth MAC from Android Settings, write it via SixLink's existing USB `0xF5` screen, press the PS button, and inspect `dumpsys bluetooth_manager` / `dumpsys input` to confirm whether OxygenOS Android 16 drops the connection as expected by AOSP.
4. **ESP32 Firmware (`firmware/esp32-bridge/`):** Preserved in-repo as **experimental / optional** only; no longer a project requirement or active blocker.
