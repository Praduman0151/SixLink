# SixLink Bluetooth Architecture Audit (Phase Zero)

**Date:** 2026-12-04  
**Repository:** `Praduman0151/SixLink`  
**Audited branch:** `main`  
**Audited HEAD:** `43dfa558bd07ea9ba1b90cc7fe6267025ded54d6` (`43dfa55 feat: SixLink v1.0.0 — PC Wi-Fi Relay, adaptive icons, and Midnight Console polish`)  
**Target Android:** 10–16 (project `minSdk 26`, `targetSdk 35`, `compileSdk 35`)  
**Primary test device (reported):** OnePlus Nord 5, Android 16, SDK 36  
**Scope:** Repository inspection only. No architectural code changes, no firmware build, no hardware Bluetooth tests performed in this audit.

## A. Existing Bluetooth functionality in SixLink

### Android app

| Area | Current state | Evidence |
|---|---|---|
| Bluetooth Classic HID host (DS3 connects directly to Android) | **Not implemented.** No `BluetoothDevice`, `BluetoothAdapter`, `BluetoothHidHost`, `BluetoothHidDevice`, `BluetoothProfile`, bonding, SDP, or HID-host code. | `rg` over `app/core-*` finds only BLE scan + InputDevice checks for virtual Xbox pad. |
| Native Android DS3 gamepad mode | **Not implemented.** App only verifies virtual Xbox 360 device `045E:028E` via `InputManager`. | `SixLinkViewModel.xboxDevice()`, `startVerify()`; `SixLinkApp` "Input API Verified/Standby". |
| ESP32 BLE bridge discovery | **Implemented (discovery only).** Scans BLE manufacturer data company `0xFFFF`, parses 6-byte classic BD_ADDR, upserts by BLE address, autofills MAC for 0xF5 pairing. | `BridgeBleScanner.kt`, `SixLinkBridgeBeacon.kt`, `BridgeDiscoveryList.kt`, `SixLinkViewModel.startBridgeScan()/pairHostMac()`, `SixLinkApp` Wireless tab. |
| BLE permissions | **Implemented.** Android 12+: `BLUETOOTH_SCAN` with `neverForLocation` + `BLUETOOTH_CONNECT`. Android <=11: `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION` maxSdk 30. Runtime request only on scan tap. | `AndroidManifest.xml`, `MainActivity.blePermissionLauncher`, `BridgeBleScanner.requiredPermissions()/hasPermissions()`. |
| DS3 USB sixpair/F2/F4/F5 | **Implemented over USB only.** F2 wake/read device MAC, F4 operational, F5 get/set host MAC with read-back verification. | `Ds3ControlCommands.kt`, `Ds3UsbTransport.kt`, `Ds3UsbRepository.readMacInfo()/writeHostMac()`. |
| PC Wi-Fi relay | **Implemented.** UDP SLK1 receiver feeds DS3 states into existing virtual Xbox UHID path. | `PcRelayReceiver.kt`, `SixLinkRelayProtocol.kt`, `tools/pc-relay/sixlink_pc_relay.py`. |
| Virtual Xbox 360 HID | **Implemented and central to existing modes.** USB DS3 and PC relay states go through `Xbox360ReportEncoder` -> `UhidController`/Shizuku user service -> `/dev/uhid` or `/dev/uinput` fallback. | `UhidController.kt`, `SixLinkUserService.kt`, `NativeUhid.kt`, `uhid_bridge.cpp`. |

### Firmware

| Area | Current state | Evidence |
|---|---|---|
| ESP32 bridge scaffold | **Present in repo, not build-verified in this audit.** Bluepad32 platform + BTstack, original ESP32 dual-mode config. | `firmware/esp32-bridge/*` |
| DS3 Bluetooth Classic host | **Intended via Bluepad32.** Platform allows incoming connections, starts scanning/autoconnect, receives `on_controller_data`. | `sixlink_platform.c`: `uni_bt_allow_incoming_connections(true)`, `uni_bt_start_scanning_and_autoconnect_unsafe()`, `sixlink_on_controller_data`. |
| BLE HID peripheral to Android | **Intended via BTstack HOGP/HIDS.** Custom GATT includes GAP, Device Info, Battery, HID 0x1812; advertises name/appearance/0x1812/manufacturer data with classic BD_ADDR. | `sixlink_hogp.gatt`, `sixlink_platform.c`, `sixlink_bridge.h`. |
| DS3 -> Xbox mapping in firmware | **Implemented in scaffold.** Maps gamepad axes/buttons/dpad to Xbox360-like 13-byte report payload; sends through HIDS input report ID 1. | `sixlink_platform.c` `scale_axis/scale_trigger/map_dpad/map_buttons`, `sixlink_hid_report_t`. |

## B. ESP32 board and Bluetooth stack target

### Board/target

- **Configured target:** original ESP32 only. `sdkconfig.defaults.esp32` comment: "Original ESP32 only (ESP32-S3/C3 lack BR/EDR Classic Bluetooth needed by DualShock 3)".
- **Build system:** ESP-IDF CMake project, `project(sixlink-bridge)`, `idf.py set-target esp32` in README.
- **Bluepad32 dependency:** expected external checkout via `BLUEPAD32_ROOT` or sibling `../../bluepad32`; includes `${BLUEPAD32_ROOT}/src/components` and BTstack ESP32 component CMake.

### Stack

- **Controller host / DS3 protocol:** Bluepad32 platform API (`uni_platform_set_custom`, `uni_bt_*`, `uni_hid_device_t`, `uni_controller_t`).
- **BLE GATT/HID device:** BTstack APIs (`att_server_init`, `hids_device_*`, `battery_service_server_*`, `gap_advertisements_*`, `sm_*`).
- **ESP-IDF Bluetooth config:** `CONFIG_BT_ENABLED=y`, `CONFIG_BT_CONTROLLER_ONLY=y`, `CONFIG_BTDM_CTRL_MODE_BTDM=y`, BR/EDR ACL max 5, BLE max conn 5, sync conn 0, auto latency on, modem sleep off. `CONFIG_BLUEPAD32_PLATFORM_CUSTOM=y`, `CONFIG_BTSTACK_AUDIO=n`.

### Relevant firmware files

- `firmware/esp32-bridge/CMakeLists.txt`
- `firmware/esp32-bridge/main/CMakeLists.txt`
- `firmware/esp32-bridge/sdkconfig.defaults`
- `firmware/esp32-bridge/sdkconfig.defaults.esp32`
- `firmware/esp32-bridge/main/main.c`
- `firmware/esp32-bridge/main/sixlink_bridge.h`
- `firmware/esp32-bridge/main/sixlink_hogp.gatt`
- `firmware/esp32-bridge/main/sixlink_platform.c`
- `firmware/esp32-bridge/README.md`

## C. Can existing firmware support simultaneous DS3 Classic hosting and BLE HID peripheral?

**Audit answer: Architecturally intended, but not verified.**

Evidence supporting intent:

- `CONFIG_BTDM_CTRL_MODE_BTDM=y` enables dual-mode controller.
- Bluepad32 BR/EDR max ACL 5 and BLE max conn 5 are configured.
- Platform disables Bluepad32 BLE service (`uni_bt_service_set_enabled(false)`) and initializes its own ATT/HIDS/Battery services, avoiding Bluepad32's default BLE config GATT ownership.
- It calls `uni_bt_allow_incoming_connections(true)` and `uni_bt_start_scanning_and_autoconnect_unsafe()` for DS3 Classic side while advertising BLE HOGP.
- GATT database imports BTstack battery/HIDS services and adds device info/PnP ID for Xbox 360 identity.

Risks / unknowns blocking a "yes":

1. **No build performed here.** Firmware depends on external Bluepad32/BTstack checkout and ESP-IDF toolchain not exercised in this audit.
2. **BTstack + Bluepad32 integration detail.** Bluepad32 wraps BTstack; taking over `att_server_init` and HIDS while Bluepad32 manages BTstack run loop can be sensitive to init order/service ownership. Needs compilation and runtime proof.
3. **Dual-role resource pressure.** DS3 Classic HID + BLE HOGP + security/bonding + notifications may hit memory/timing limits on original ESP32; sdkconfig sets performance opts but no measured profile.
4. **HOGP compatibility.** Android HOGP acceptance of this specific descriptor/report-reference/boot-mode/PnP/advertising combination is untested on target phone.
5. **Reconnect/pairing behavior.** Code advertises after disconnect and sends neutral report on DS3 disconnect, but no hardware reconnect matrix evidence.
6. **GATT import/compile path.** `target_gatt` depends on BTstack CMake utility; build must confirm `sixlink_hogp.gatt` compiles and generated header is used correctly.

**Conclusion:** Do not claim simultaneous Classic host + BLE HID peripheral works until built, flashed, and validated on real ESP32 + DS3 + Android 16.

## D. Can OnePlus Nord 5 stock Android Bluetooth HID Host recognize a DS3 after USB F5 pairing?

**Audit answer: Unknown / not tested.**

What the repo currently proves:

- App can read DS3 MAC (F2) and host MAC (F5) over USB and write F5 with read-back.
- App can scan BLE for ESP32 bridge beacons and autofill classic BD_ADDR for sixpair.
- App has no Android Bluetooth Classic pairing/connect/HID host code path.

What is not proven:

- Whether stock Android 16 on OnePlus Nord 5 exposes a usable Bluetooth address to a normal app/Shizuku for sixpair targeting in a supported way.
- Whether Android's Bluetooth HID Host accepts a DS3 after F5 host-address programming.
- Whether the DS3 appears as an `InputDevice`, what key layout/axes/sources it exposes, and whether events are stable.
- Whether disconnect/reconnect works without root or unsupported hidden APIs.

This is the key Phase One experiment. It must be answered with ADB logs and InputDevice evidence, not assumptions.

## E. Which route is technically feasible without root?

| Route | Feasibility without root | Status | Notes |
|---|---|---|---|
| USB DS3 -> SixLink -> Shizuku `/dev/uhid` virtual Xbox 360 | **Feasible and already implemented.** | Working code path exists. | Requires Shizuku service and USB permission. Not native DS3 Bluetooth. |
| PC Wi-Fi relay -> SixLink -> Shizuku `/dev/uhid` virtual Xbox 360 | **Feasible and already implemented.** | Working code path exists. | Requires Windows PC + DsHidMini/BthPS3; no extra Android root. |
| ESP32 DS3 Classic host -> BLE HID gamepad -> Android | **Likely feasible without root on Android side, but unproven end-to-end.** | Firmware scaffold exists; Android has BLE scanner/autofill only. | Most promising no-root wireless path if direct DS3 HID fails. Needs hardware validation. |
| Direct DS3 Bluetooth Classic -> stock Android HID host as native controller | **Unknown.** | No implementation/test evidence. | Depends on Android HID host behavior and supported way to obtain/set pairing address. Must be Phase One gate. |
| Normal Android app implementing custom Bluetooth Classic HID host for DS3 | **Not feasible with public Android app APIs.** | Not implemented; should not be pursued as normal app path. | Android does not expose a public app API to act as a BR/EDR HID host stack. |
| Unsupported hidden API/reflection Bluetooth hacks | **Out of scope / not acceptable.** | None. | Violates project constraints and reliability goal. |

## F. Exact implementation plan, file by file

### Phase Zero — audit and guardrails (this phase)

- `docs/BLUETOOTH_ARCHITECTURE_AUDIT.md` — this audit.
- No production code changes required beyond documentation.

### Phase One — direct DS3 native Bluetooth experiment (`feat/ds3-native-bluetooth`)

**Goal:** determine whether stock Android can accept DS3 as native InputDevice after USB F5 pairing, without root/hidden APIs.

Files to add/modify:

- `docs/DS3_BLUETOOTH_TEST_RESULTS.md` — ADB evidence, InputDevice dumps, blockers, decision gate.
- `docs/BLUETOOTH_COMPATIBILITY_MATRIX.md` — initial matrix with OnePlus Nord 5 / Android 16 / DS3 test row.
- `tools/bluetooth/` (new, scripts only; no app hidden APIs) — optional helper scripts for `adb shell dumpsys input`, `getevent`, `dumpsys bluetooth_manager`, logcat capture.
- `core-usb-ds3/src/main/kotlin/com/sixlink/usb/ds3/Ds3ControlCommands.kt` — only if needed for clearer F2/F5 diagnostics; keep existing behavior.
- `core-usb-ds3/src/main/kotlin/com/sixlink/usb/ds3/Ds3UsbTransport.kt` — only if needed for explicit readback/logging hooks; avoid behavior change.
- `app/src/main/kotlin/com/sixlink/app/SixLinkViewModel.kt` — optional diagnostic surface for "host BT address source unavailable on stock Android" / experiment status; no unsupported address retrieval.
- `app/src/main/kotlin/com/sixlink/app/SixLinkApp.kt` — optional diagnostics UI text only.
- `app/src/test` / `core-usb-ds3/src/test` — tests for any new parsing/formatting logic.

**Hard constraints:** no `BluetoothAdapter.getAddress()` reliance for normal app; no reflection/hidden API; no fake native-controller success state.

### Phase Two — ESP32 DS3 Classic -> BLE HID bridge (`feat/ds3-esp32-ble-bridge`)

**Goal:** make firmware a reliable, measured BLE gamepad bridge.

Files to modify:

- `firmware/esp32-bridge/main/sixlink_platform.c` — pairing/reconnect robustness, neutral report on disconnect, connection-interval tuning, notification gating, error handling, optional LED/battery behavior.
- `firmware/esp32-bridge/main/sixlink_hogp.gatt` — verify HID report map/reference/boot characteristics as needed for Android compatibility; keep descriptor aligned with Android expectations.
- `firmware/esp32-bridge/main/sixlink_bridge.h` — report struct/constants only if descriptor changes.
- `firmware/esp32-bridge/main/main.c` — init/logging only if needed.
- `firmware/esp32-bridge/sdkconfig.defaults*` — only proven config changes.
- `firmware/esp32-bridge/CMakeLists.txt`, `main/CMakeLists.txt` — build fixes only.
- `firmware/esp32-bridge/README.md` — exact build/flash/pair/recover instructions, hardware matrix, known limitations.
- `docs/ESP32_BLE_BRIDGE.md` — architecture, protocol mapping, measurements, troubleshooting.

Validation required before merge: `idf.py build` for `esp32`; flash on original ESP32; DS3 pairing; Android input device appearance; reconnect; latency sampling.

### Phase Three — Android integration / shared abstraction (`feat/bluetooth-input-abstraction` or phase branch)

**Goal:** add native Bluetooth/ESP32 bridge awareness without breaking USB/Shizuku/relay paths.

Files to modify/add:

- `core-model/src/main/kotlin/com/sixlink/core/model/*` — add small source/backend state models if needed; keep parser/calibration/encoder reusable.
- `core-usb-ds3/*` — preserve existing USB source; expose clean interface for controller source if refactored.
- `core-shizuku-input/*` — keep execution backend; no behavior regression.
- `app/src/main/kotlin/com/sixlink/app/SixLinkViewModel.kt` — orchestrate source state machine; distinguish Native Android Gamepad vs Virtual Xbox Device Ready.
- `app/src/main/kotlin/com/sixlink/app/SixLinkApp.kt` — UI states listed by directive.
- `app/src/main/kotlin/com/sixlink/app/BridgeBleScanner.kt` — keep as ESP32 discovery; may evolve to source discovery metadata.
- `app/src/main/kotlin/com/sixlink/app/*InputSource*.kt` (new) — only if it reduces duplication; otherwise minimal interfaces in existing modules.
- Tests under affected modules for state transitions and no-regression mappings.

**Non-goal:** do not claim input interception/conversion for native Android Bluetooth mode.

### Phase Four — reliability/perf

- `docs/BLUETOOTH_COMPATIBILITY_MATRIX.md` — complete device/firmware/Android matrix.
- `docs/DS3_BLUETOOTH_TEST_RESULTS.md`, `docs/ESP32_BLE_BRIDGE.md` — measured p50/p95/p99 latency, reconnect times, dropped reports, CPU/memory.
- Test additions in relevant modules; no deleted failing tests.

## G. Hardware required

### Existing / already assumed by repo

| Item | Purpose | Status |
|---|---|---|
| OnePlus Nord 5 (Android 16, SDK 36) | Primary Android test target | Reported available. |
| Sony DualShock 3 / compatible clone | Controller under test | Required; at least one reported/assumed. |
| USB-C OTG cable/adapter | USB DS3 connection, F2/F5 sixpair, diagnostics | Required for existing USB path. |
| PC with Windows 10/11 + Bluetooth + DsHidMini/BthPS3 | Existing PC Wi-Fi relay path | Optional existing path; useful for comparison. |
| Original ESP32 / ESP32-WROOM-32 dev board | DS3 Classic host + BLE HID bridge | Required for Phase Two if not already on hand. |

### Additional purchases / items to confirm

| Item | Why needed | Priority |
|---|---|---|
| Known-good original ESP32-WROOM-32 dev board (CP2102/CH340) | Phase Two firmware build/flash/runtime. ESP32-S3/C3 unsuitable. | High if not already owned. |
| Genuine Sony DualShock 3 | Baseline compatibility; clones behave differently. | High. |
| ShanWan clone DS3 | Clone compatibility matrix. | Medium/High. |
| Gasia clone DS3 | Clone compatibility matrix. | Medium/High. |
| USB data cable known to carry data (not charge-only) | Sixpair/F2/F5 and USB streaming tests. | High. |
| Optional BLE packet sniffer / Android HCI snoop access | Latency and disconnect diagnosis. | Medium; useful, not required for first pass. |
| Optional second Android device | Compare stock HID host behavior across OEMs/Android versions. | Medium. |

## Android API / platform restrictions (audit findings)

- **No public app API for Bluetooth Classic HID host.** A normal app cannot become the DS3 host stack. Do not implement fake HID host in-app.
- **Bluetooth MAC address access is restricted.** `BluetoothAdapter.getAddress()` is not a reliable/supported path for ordinary apps on modern Android. Any Phase One plan must not depend on unsupported reflection.
- **BLE scanning permissions changed in Android 12+.** Already handled in manifest/scanner; runtime request remains scan-tap only.
- **Background/service restrictions.** Existing foreground service is `connectedDevice`; Wi-Fi relay already uses it. Any Bluetooth work must respect Android 10–16 foreground/background limits.
- **Input routing.** Native gamepad mode means Android/InputManager owns input; SixLink must not claim interception/conversion. Virtual Xbox mode is the only mode where SixLink owns report generation.
- **Shizuku dependency for virtual device.** `/dev/uhid` path remains shell-user-service based; no regression acceptable.

## Bluetooth stack compatibility risks

1. **Bluepad32 + custom BTstack ATT/HIDS ownership.** Current scaffold disables `uni_bt_service` and initializes ATT/HIDS itself. This can work, but init order and Bluepad32 expectations must be validated by build/runtime.
2. **ESP32 dual-mode coexistence.** Classic DS3 + BLE HOGP simultaneously can cause timing/memory/pairing edge cases.
3. **Android HOGP quirks.** Report descriptor, report reference, boot protocol, battery/service ordering, and advertising fields may affect acceptance on Android/OEM builds.
4. **DS3 clone variation.** Genuine/ShanWan/Gasia differ in pairing, feature reports, and reconnect behavior.
5. **Reconnect semantics.** DS3 expects host MAC in F5; ESP32/Android address stability matters.
6. **No CI for firmware.** Repo has no visible GitHub workflows; firmware regressions will be easy to miss without local build discipline.

## Existing tests and CI

### Tests present

- `core-model`: Ds3Calibration, Ds3EndpointResolver, Ds3QuirkDetector, Ds3ReportParser, Xbox360HidDescriptor, Xbox360ReportEncoder, SixLinkBridgeBeacon, BridgeDiscoveryList, SixLinkRelayProtocol.
- `core-usb-ds3`: Ds3ControlCommands, Ds3MacAddress, Ds3OutputReport.
- `core-shizuku-input`: InputProtocol, ShizukuAvailability, UhidController.

### CI/workflows

- **No `.github/workflows` found.** Validation currently manual/local.

### Test execution status in this audit

- **Not run.** This Phase Zero pass inspected code and produced the audit only; no Gradle test/build executed here yet.

## Recommended implementation (order)

1. **Keep Phase One as experiment/gate, not product rewrite.** Add diagnostics/docs only; obtain real ADB evidence on OnePlus Nord 5 before claiming native DS3 Bluetooth support.
2. **Treat ESP32 BLE bridge as primary no-root wireless fallback/product path** unless Phase One proves reliable stock Android DS3 HID support.
3. **Do not merge ESP32 firmware assumptions without `idf.py build` + hardware matrix.** Current firmware is a scaffold.
4. **Introduce small shared abstractions only when Phase Three starts.** Avoid moving working USB/Shizuku/relay code before tests cover behavior.
5. **Preserve virtual Xbox path as execution backend.** Native Bluetooth mode should be observational/native-input only; virtual mode should reuse existing encoder/UHID.

## Exact files needing modification by phase (summary)

| Phase | Files |
|---|---|
| P0 Audit | `docs/BLUETOOTH_ARCHITECTURE_AUDIT.md` |
| P1 Native DS3 experiment | `docs/DS3_BLUETOOTH_TEST_RESULTS.md`, `docs/BLUETOOTH_COMPATIBILITY_MATRIX.md`, optional `tools/bluetooth/*`, optional diagnostics in `app/.../SixLinkViewModel.kt`, `app/.../SixLinkApp.kt`, tests only for new logic |
| P2 ESP32 bridge | `firmware/esp32-bridge/main/sixlink_platform.c`, `sixlink_hogp.gatt`, `sixlink_bridge.h`, `main.c` as needed, `sdkconfig.defaults*`, CMake/README, `docs/ESP32_BLE_BRIDGE.md` |
| P3 Android integration | `app/.../SixLinkViewModel.kt`, `SixLinkApp.kt`, optional new source/backend interfaces under `app` or `core-model`, tests; preserve `core-usb-ds3`, `core-shizuku-input`, encoder/descriptor |
| P4 Reliability/perf | docs matrix/results, targeted tests, instrumentation hooks; no feature-removal regressions |

## Audit verdict

- **Repo is real and at reported v1.0.0 commit.** No code drift detected during inspection.
- **No native DS3 Bluetooth Classic implementation exists.** Only BLE scanner for ESP32 beacon + USB sixpair commands.
- **ESP32 firmware exists but is unverified.** It is architecturally aimed at original ESP32 dual-mode DS3 host + BLE HOGP, but build/hardware proof is missing.
- **Phase One decision gate is mandatory.** Direct stock Android DS3 HID support must be proven with evidence; otherwise proceed to ESP32 bridge path.
