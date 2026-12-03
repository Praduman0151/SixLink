#!/usr/bin/env python3
"""
SixLink PC Wi-Fi Wireless Relay (Zero-dependency Python 3 + Windows XInput).

Polls an XInput controller (e.g., DualShock 3 via DsHidMini + BthPS3 on Windows 10/11)
at 250 Hz and streams 22-byte SLK1 UDP packets to the SixLink Android app on port 26761.
"""

from __future__ import annotations

import argparse
import ctypes
from ctypes import wintypes
import socket
import struct
import sys
import time

MAGIC = b"SLK1"
DEFAULT_PORT = 26761
FLAG_HEARTBEAT = 0x01
FLAG_ACTIVE_INPUT = 0x02
BATTERY_UNKNOWN = 0xFF

# XInput button constants
XINPUT_GAMEPAD_DPAD_UP = 0x0001
XINPUT_GAMEPAD_DPAD_DOWN = 0x0002
XINPUT_GAMEPAD_DPAD_LEFT = 0x0004
XINPUT_GAMEPAD_DPAD_RIGHT = 0x0008
XINPUT_GAMEPAD_START = 0x0010
XINPUT_GAMEPAD_BACK = 0x0020
XINPUT_GAMEPAD_LEFT_THUMB = 0x0040
XINPUT_GAMEPAD_RIGHT_THUMB = 0x0080
XINPUT_GAMEPAD_LEFT_SHOULDER = 0x0100
XINPUT_GAMEPAD_RIGHT_SHOULDER = 0x0200
XINPUT_GAMEPAD_GUIDE = 0x0400
XINPUT_GAMEPAD_A = 0x1000
XINPUT_GAMEPAD_B = 0x2000
XINPUT_GAMEPAD_X = 0x4000
XINPUT_GAMEPAD_Y = 0x8000


class XINPUT_GAMEPAD(ctypes.Structure):
    _fields_ = [
        ("wButtons", wintypes.WORD),
        ("bLeftTrigger", wintypes.BYTE),
        ("bRightTrigger", wintypes.BYTE),
        ("sThumbLX", ctypes.c_short),
        ("sThumbLY", ctypes.c_short),
        ("sThumbRX", ctypes.c_short),
        ("sThumbRY", ctypes.c_short),
    ]


class XINPUT_STATE(ctypes.Structure):
    _fields_ = [
        ("dwPacketNumber", wintypes.DWORD),
        ("Gamepad", XINPUT_GAMEPAD),
    ]


class XINPUT_BATTERY_INFORMATION(ctypes.Structure):
    _fields_ = [
        ("BatteryType", wintypes.BYTE),
        ("BatteryLevel", wintypes.BYTE),
    ]


def load_xinput():
    for dll in ("XInput1_4.dll", "xinput1_4.dll", "XInput9_1_0.dll", "xinput9_1_0.dll"):
        try:
            lib = ctypes.WinDLL(dll)
            lib.XInputGetState.argtypes = [wintypes.DWORD, ctypes.POINTER(XINPUT_STATE)]
            lib.XInputGetState.restype = wintypes.DWORD
            return lib, dll
        except OSError:
            continue
    raise RuntimeError("Could not load XInput1_4.dll or XInput9_1_0.dll (Windows required)")


def scale_x_axis(raw: int) -> int:
    # XInput [-32768..32767] -> DS3 uint8 [0..255], 0x80 center
    v = int(round(128.0 + (raw / 32768.0) * 127.0))
    return max(0, min(255, v))


def scale_y_axis(raw: int) -> int:
    # XInput +Y is UP, whereas HID/DS3 +Y is DOWN.
    v = int(round(128.0 - (raw / 32768.0) * 127.0))
    return max(0, min(255, v))


def encode_slk1(gp: XINPUT_GAMEPAD, sequence: int, flags: int, battery_pct: int) -> bytes:
    w = gp.wButtons
    b2 = 0
    if w & XINPUT_GAMEPAD_BACK:
        b2 |= 0x01
    if w & XINPUT_GAMEPAD_LEFT_THUMB:
        b2 |= 0x02
    if w & XINPUT_GAMEPAD_RIGHT_THUMB:
        b2 |= 0x04
    if w & XINPUT_GAMEPAD_START:
        b2 |= 0x08
    if w & XINPUT_GAMEPAD_DPAD_UP:
        b2 |= 0x10
    if w & XINPUT_GAMEPAD_DPAD_RIGHT:
        b2 |= 0x20
    if w & XINPUT_GAMEPAD_DPAD_DOWN:
        b2 |= 0x40
    if w & XINPUT_GAMEPAD_DPAD_LEFT:
        b2 |= 0x80

    b3 = 0
    if gp.bLeftTrigger >= 64:
        b3 |= 0x01
    if gp.bRightTrigger >= 64:
        b3 |= 0x02
    if w & XINPUT_GAMEPAD_LEFT_SHOULDER:
        b3 |= 0x04
    if w & XINPUT_GAMEPAD_RIGHT_SHOULDER:
        b3 |= 0x08
    if w & XINPUT_GAMEPAD_Y:
        b3 |= 0x10
    if w & XINPUT_GAMEPAD_B:
        b3 |= 0x20
    if w & XINPUT_GAMEPAD_A:
        b3 |= 0x40
    if w & XINPUT_GAMEPAD_X:
        b3 |= 0x80

    b4 = 0x01 if (w & XINPUT_GAMEPAD_GUIDE) else 0x00

    lx = scale_x_axis(gp.sThumbLX)
    ly = scale_y_axis(gp.sThumbLY)
    rx = scale_x_axis(gp.sThumbRX)
    ry = scale_y_axis(gp.sThumbRY)
    l2 = max(0, min(255, int(gp.bLeftTrigger)))
    r2 = max(0, min(255, int(gp.bRightTrigger)))
    bat = battery_pct if 0 <= battery_pct <= 100 else BATTERY_UNKNOWN

    return struct.pack(
        ">4sIBBBBBBBBBBBBB3x",
        MAGIC,
        sequence & 0xFFFFFFFF,
        flags & 0xFF,
        b2,
        b3,
        b4,
        lx,
        ly,
        rx,
        ry,
        l2,
        r2,
        bat,
    )


def read_battery_pct(lib, slot: int) -> int:
    get_bat = getattr(lib, "XInputGetBatteryInformation", None)
    if get_bat is None:
        return BATTERY_UNKNOWN
    try:
        get_bat.argtypes = [wintypes.DWORD, wintypes.BYTE, ctypes.POINTER(XINPUT_BATTERY_INFORMATION)]
        get_bat.restype = wintypes.DWORD
        info = XINPUT_BATTERY_INFORMATION()
        # DEVTYPE_GAMEPAD = 0x00
        if get_bat(slot, 0x00, ctypes.byref(info)) != 0:
            return BATTERY_UNKNOWN
        # BatteryType 0 = DISCONNECTED, 1 = WIRED
        if info.BatteryType == 0:
            return BATTERY_UNKNOWN
        if info.BatteryType == 1:
            return 100
        # BatteryLevel: 0=EMPTY, 1=LOW, 2=MEDIUM, 3=FULL
        return {0: 10, 1: 30, 2: 65, 3: 100}.get(info.BatteryLevel, BATTERY_UNKNOWN)
    except Exception:
        return BATTERY_UNKNOWN


def main() -> int:
    parser = argparse.ArgumentParser(description="SixLink PC Wi-Fi XInput -> Android UDP Relay")
    parser.add_argument("phone_ip", help="Phone LAN IPv4 address shown in SixLink Wireless tab")
    parser.add_argument("--port", type=int, default=DEFAULT_PORT, help="UDP port (default: 26761)")
    parser.add_argument("--slot", type=int, default=0, choices=[0, 1, 2, 3], help="XInput slot (0..3)")
    parser.add_argument("--hz", type=int, default=250, help="Polling rate in Hz (default: 250)")
    args = parser.parse_args()

    xinput, dll_name = load_xinput()
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    target = (args.phone_ip, args.port)

    interval = 1.0 / max(30, args.hz)
    heartbeat_interval = 0.20  # 5 Hz idle heartbeat
    seq = 1
    last_packet_num = -1
    last_send_time = 0.0
    last_battery_check = 0.0
    battery_pct = BATTERY_UNKNOWN
    state = XINPUT_STATE()
    connected = False

    print(f"[SixLink Relay] Loaded {dll_name} | XInput slot {args.slot} -> {target[0]}:{target[1]} @ {args.hz} Hz")
    print("[SixLink Relay] Press Ctrl+C to stop.")

    try:
        while True:
            now = time.perf_counter()
            res = xinput.XInputGetState(args.slot, ctypes.byref(state))
            if res != 0:
                if connected:
                    print(f"[SixLink Relay] Controller slot {args.slot} disconnected.")
                    connected = False
                if now - last_send_time >= heartbeat_interval:
                    pkt = encode_slk1(XINPUT_GAMEPAD(), seq, FLAG_HEARTBEAT, BATTERY_UNKNOWN)
                    sock.sendto(pkt, target)
                    seq = (seq + 1) & 0xFFFFFFFF
                    last_send_time = now
                time.sleep(0.05)
                continue

            if not connected:
                print(f"[SixLink Relay] Controller slot {args.slot} connected!")
                connected = True

            if now - last_battery_check >= 2.0:
                battery_pct = read_battery_pct(xinput, args.slot)
                last_battery_check = now

            changed = state.dwPacketNumber != last_packet_num
            if changed or (now - last_send_time >= heartbeat_interval):
                flags = FLAG_ACTIVE_INPUT if changed else FLAG_HEARTBEAT
                pkt = encode_slk1(state.Gamepad, seq, flags, battery_pct)
                sock.sendto(pkt, target)
                seq = (seq + 1) & 0xFFFFFFFF
                last_packet_num = state.dwPacketNumber
                last_send_time = now

            elapsed = time.perf_counter() - now
            sleep_for = interval - elapsed
            if sleep_for > 0:
                time.sleep(sleep_for)
    except KeyboardInterrupt:
        print("\n[SixLink Relay] Stopped.")
    finally:
        sock.close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
