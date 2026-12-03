# SixLink

Phase 1 verification app for a USB DualShock 3 controller exposed to Android as a
virtual Xbox 360 HID gamepad through Shizuku and `/dev/uhid`.

## Modules

- `:core-model` — pure JVM DS3 parsing, calibration, quirk detection, endpoint
  selection, Xbox 360 HID descriptor and report encoder.
- `:core-usb-ds3` — Android USB host transport, permission handling and the
  DS3 control/feature report commands.
- `:core-shizuku-input` — Shizuku UserService (UID 2000) plus the JNI bridge to
  `/dev/uhid` (primary) and `/dev/uinput` (fallback).
- `:app` — minimal Phase 1 verification screen.

## Build

```sh
# The NDK ships x86_64 host binaries only; build the arm64 bridge with Termux clang.
tools/build-uhid-bridge.sh

./gradlew --no-daemon :core-model:test :core-usb-ds3:test \
    :core-shizuku-input:test :app:assembleDebug
```

No GitHub remote is configured. All work is local.

## Phase 1 scope

The UI must show real connection states only. It must not claim the virtual
gamepad is live until `InputManager` reports a `045E:028E` device.
