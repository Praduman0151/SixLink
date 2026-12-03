# SixLink ESP32 Dual-Mode Wireless Bridge

Turns an **original ESP32** (not ESP32-S3 or ESP32-C3, which lack Bluetooth Classic BR/EDR hardware) into a wireless DualShock 3 -> Android BLE-HID (`045E:028E` Xbox 360) bridge using **Bluepad32** + **BTstack**.

## Why this works without root
Unrooted Android drops the DualShock 3's unbonded Classic BT L2CAP (`PSM 0x11` / `0x13`) handshake. This firmware accepts the DS3 on Classic BT inside Bluepad32, exposes a standard bonded BLE HID-over-GATT (`0x1812`) Xbox 360 gamepad to Android, and broadcasts the ESP32's Classic `BD_ADDR` in BLE manufacturer data (`0xFFFF`) so the **SixLink** app discovers it in one tap and writes `0xF5` over USB-OTG (`sixpair`).

## Build & Flash (ESP-IDF v5.x)

```sh
git clone --recursive https://github.com/ricardoquesada/bluepad32.git
export BLUEPAD32_ROOT=/path/to/bluepad32

cd firmware/esp32-bridge
idf.py set-target esp32
idf.py build flash monitor
```

## Pair a DualShock 3 from Android (No PC needed)
1. Power on the ESP32 bridge (`SixLink-Bridge` starts advertising via BLE).
2. Connect the DualShock 3 to your Android phone via USB-OTG.
3. Open **SixLink -> Wireless -> Scan for SixLink Bridge**.
4. Tap **Pair (0xF5)** on the discovered bridge, then unplug USB and press the PS button.
5. Pair `SixLink-Bridge` once in Android's Bluetooth Settings (Just Works BLE HID).
