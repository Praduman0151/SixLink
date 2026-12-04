# ESP32 Hardware Flashing & Physical Validation Guide

**Branch:** `feat/ds3-esp32-ble-validation`
**Verified CI Build:** Commit `f4fe6fb37f45aec25aaee64701e75f5c81af137b` — [GitHub Actions Run `47305519455`](https://github.com/Praduman0151/SixLink/actions/runs/47305519455)
**Target Hardware:** Original **ESP32-WROOM-32** development board (with Bluetooth Classic BR/EDR + BLE).
> **Note:** ESP32-S3, ESP32-C3, ESP32-C6, and ESP32-H2 are **not supported** because they lack Bluetooth Classic (BR/EDR) required by the DualShock 3.

---

## 1. Required USB Driver & Flashing Tools

### USB-to-UART Bridge Driver (Host PC)
Identify the USB-UART chip on your ESP32-WROOM-32 dev board:
- **CP2102 / CP210x (Silicon Labs):** Usually built into Linux/macOS; on Windows install the Silicon Labs CP210x VCP driver.
- **CH340 / CH341 (WCH):** Usually built into modern Linux; on Windows/macOS install the WCH CH340 driver.

Verify serial port detection after plugging in the board:
- **Linux:** `ls /dev/ttyUSB* /dev/ttyACM*` (ensure your user is in the `dialout` or `uucp` group: `sudo usermod -aG dialout "$USER"`).
- **macOS:** `ls /dev/cu.usbserial* /dev/cu.SLAB_USBtoUART*`
- **Windows:** Check **Device Manager → Ports (COM & LPT)** for `COMx`.

### Flashing Tools
Choose **one** of the following:
1. **Prebuilt CI Artifacts + `esptool`** (fastest; uses the exact CI-verified binaries):
   - Python 3 + `esptool` (`pip install esptool` or `python3 -m esptool`).
   - Download `esp32-bridge-build.zip` from [Run `47305519455` Artifact `15826372046`](https://github.com/Praduman0151/SixLink/actions/runs/47305519455/artifacts/15826372046) (or via CLI: `gh run download 47305519455 --repo Praduman0151/SixLink -n esp32-bridge-build`).
2. **Full Local Build + Flash with ESP-IDF `v5.5.6`:**
   - ESP-IDF `v5.5.6` (`xtensa-esp32-elf-gcc` GNU `14.2.0`) and pinned Bluepad32 (`d49ff7afb30ea29317d913b1fdea4434515cfe6e`) + BTstack (`9edb5d82ea6ec4466a393415d65030929330acdf`) with `../patches/*.patch` applied.

---

## 2. Exact Flash Offsets & Partition Configuration (From CI Build)

Parsed directly from CI `build/partition_table/partition-table.bin` and `build.log` (`CONFIG_ESPTOOLPY_FLASHSIZE_4MB=y`):

| Region / Partition | Type / Subtype | Flash Offset | Size | Binary File |
|---|---|---:|---:|---|
| Bootloader | — | `0x1000` | `26,000` bytes (`0x6590`) | `build/bootloader/bootloader.bin` |
| Partition Table | — | `0x8000` | `3,072` bytes | `build/partition_table/partition-table.bin` |
| `nvs` | data (`0x01`) / nvs (`0x02`) | `0x9000` | `24,576` bytes (`0x6000`) | *(runtime NVS)* |
| `phy_init` | data (`0x01`) / phy (`0x01`) | `0xf000` | `4,096` bytes (`0x1000`) | *(runtime PHY)* |
| `factory` (App) | app (`0x00`) / factory (`0x00`) | `0x10000` | `1,048,576` bytes (`0x100000`) | `build/sixlink-bridge.bin` (`756,272` bytes / `0xb8a30`, 28% free) |

Flash parameters reported by ESP-IDF `v5.5.6`:
- `--chip esp32`
- `--flash_mode dio`
- `--flash_size 4MB`
- `--flash_freq 40m`

---

## 3. Exact Build & Flash Commands

### Option A: Flash Prebuilt CI Artifact with `esptool`
Unzip `esp32-bridge-build.zip` and run from the extracted `esp32-bridge-build/` directory (replace `/dev/ttyUSB0` with your port):

```sh
python3 -m esptool --chip esp32 -p /dev/ttyUSB0 -b 460800 \
  --before default_reset --after hard_reset write_flash \
  --flash_mode dio --flash_size 4MB --flash_freq 40m \
  0x1000 build/bootloader/bootloader.bin \
  0x8000 build/partition_table/partition-table.bin \
  0x10000 build/sixlink-bridge.bin
```

### Option B: Build from Source & Flash with ESP-IDF `v5.5.6`
```sh
# 1. Clone and pin Bluepad32 + BTstack and apply patches
git clone --recursive https://github.com/ricardoquesada/bluepad32.git "$PWD/.bluepad32"
cd "$PWD/.bluepad32"
git checkout d49ff7afb30ea29317d913b1fdea4434515cfe6e
git submodule update --init --recursive
(cd external/btstack && git apply ../patches/*.patch)
export BLUEPAD32_ROOT="$PWD"

# 2. Build & flash SixLink ESP32 bridge
. "$IDF_PATH/export.sh"
cd /path/to/SixLink/firmware/esp32-bridge
idf.py set-target esp32
idf.py build
idf.py -p /dev/ttyUSB0 flash monitor
```

---

## 4. Serial Monitor & Expected Startup Messages

If flashing with `esptool` (Option A), open a serial monitor at **115200 baud** (`8N1`):

```sh
python3 -m serial.tools.miniterm /dev/ttyUSB0 115200
# or with ESP-IDF:
idf.py -p /dev/ttyUSB0 monitor
```

Press the **EN / RST** button on the ESP32-WROOM-32 if the boot banner scrolled past. Expected startup log sequence from `main.c` and `sixlink_platform.c`:

```text
sixlink-bridge: platform init()
sixlink-bridge: Classic BD_ADDR for SixPair 0xF5 = XX:XX:XX:XX:XX:XX
sixlink-bridge: BLE HOGP service live as 'SixLink-Bridge'
```

When a DualShock 3 connects and Android subscribes to BLE HID notifications, you should see:

```text
sixlink-bridge: controller connected: <ptr>
sixlink-bridge: controller ready: <ptr>
sixlink-bridge: Android BLE central connected (handle=0x00xx)
sixlink-bridge: HID input notifications enabled (handle=0x00xx)
```

---

## 5. Recovery Instructions if Flashing Fails

1. **Failed to connect / Timed out waiting for packet header:**
   - Hold down the **BOOT** (GPIO0) button on the ESP32-WROOM-32, tap **EN** (RST), and release **BOOT** once `esptool` prints `Connecting...` / `Writing at ...`.
   - Lower the baud rate from `460800` to `115200` (`-b 115200`) if using a long/noisy USB cable or CH340 adapter.
   - Try a data-capable USB cable and direct host USB port (avoid unpowered hubs).
2. **Permission denied on `/dev/ttyUSB0`:**
   - Linux: `sudo usermod -aG dialout "$USER"` and re-login (or `sudo chmod 666 /dev/ttyUSB0` temporarily).
3. **Corrupted NVS / stuck old Bluetooth bonds after reflashing:**
   - Erase flash completely, then reflash:
     ```sh
     python3 -m esptool --chip esp32 -p /dev/ttyUSB0 erase_flash
     ```
     Then re-run the `write_flash` command from Section 3.
4. **Boot loop / brownout reset (`Brownout detector was triggered`):**
   - Use a shorter/thicker USB cable or a powered USB port capable of supplying >= 500 mA during BT+BLE radio startup.

---

## 6. First Physical Validation Checklist (Hardware Test Gate)

**Test Equipment:**
- ESP32-WROOM-32 running `sixlink-bridge.bin` (`f4fe6fb`)
- Genuine Sony DualShock 3 (USB-OTG SixPaired via SixLink app `0xF5` to the ESP32's Classic `BD_ADDR`)
- OnePlus Nord 5 (Android 16)

| # | Validation Step | How to Verify / Capture Evidence | Status |
|---:|---|---|---|
| 1 | **ESP32 boots successfully** | Serial monitor shows `platform init()`, `Classic BD_ADDR for SixPair 0xF5 = ...`, `BLE HOGP service live as 'SixLink-Bridge'` without panic/WDT reset. | **NOT TESTED** |
| 2 | **DS3 connects to ESP32 over Bluetooth Classic** | Pair via SixLink app (`0xF5`), unplug USB, press PS button; serial log shows `controller connected` & `controller ready`, Player 1 LED lights solid. | **NOT TESTED** |
| 3 | **DS3 button and analog inputs are received** | Move sticks/triggers/buttons; verify `sixlink_on_controller_data` forwards updates without dropped/stuck state. | **NOT TESTED** |
| 4 | **ESP32 advertises the BLE HID gamepad** | Scan in SixLink app / Android Bluetooth; `SixLink-Bridge` visible with UUID `0x1812`, appearance `0x03C4`, and manufacturer data `0xFFFF` + Classic `BD_ADDR`. | **NOT TESTED** |
| 5 | **OnePlus Nord 5 (Android 16) pairs with BLE gamepad** | Pair in Android Bluetooth settings (Just Works); serial log shows `Android BLE central connected` and `HID input notifications enabled`. | **NOT TESTED** |
| 6 | **Android recognizes it as a game controller** | Run `adb shell dumpsys input` (capture device name, VID/PID, sources `GAMEPAD`/`JOYSTICK`, key layout). | **NOT TESTED** |
| 7 | **Buttons, D-pad, sticks and triggers work correctly** | Test all 16 buttons, 8-way D-pad + neutral, left/right sticks, and analog L2/R2 in Android gamepad tester & real game. | **NOT TESTED** |
| 8 | **Disconnect and reconnect work** | Toggle Android BT off/on, power-cycle DS3, reset ESP32; confirm clean reconnection without re-pairing or stuck state. | **NOT TESTED** |
| 9 | **Neutral input is sent after controller disconnect** | Hold a stick/button while turning off DS3; verify `sixlink_on_device_disconnected` sends `sixlink_neutral_report()` and Android sees centered axes / released buttons. | **NOT TESTED** |
| 10 | **30-minute stability test completes** | Active 30-min gameplay/input session with no unexpected BLE/Classic disconnects, no input lag spikes, and no crash/brownout. | **NOT TESTED** |
