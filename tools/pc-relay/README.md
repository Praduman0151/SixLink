# SixLink PC Wi-Fi Wireless Relay (Free, No Extra Hardware)

Use your Windows 10/11 PC's Bluetooth adapter (with **DsHidMini** + **BthPS3**) to play DualShock 3 **wirelessly** on your Android phone or TV over 5 GHz Wi-Fi — zero extra ESP32 hardware and zero `pip install` dependencies.

## 3-Step Setup (Windows 10/11)
1. **Connect DualShock 3 to Windows wirelessly**:
   - Install **BthPS3** + **DsHidMini** (set DsHidMini mode to **XInput** so Windows exposes it on XInput slot 0).
2. **Start the SixLink Wi-Fi Receiver on Android**:
   - Open **SixLink -> Wireless** tab and tap **Start Wi-Fi Receiver**.
   - Note your phone's LAN IP (e.g. `192.168.1.5`) shown on screen.
3. **Run the relay on Windows**:
   - Double-click `start_relay.bat` (or run `python sixlink_pc_relay.py <PHONE_IP>`).
   - SixLink receives 250 Hz `SLK1` UDP packets on port `26761` and injects them into `/dev/uhid` as a real Xbox 360 gamepad (`045E:028E`).
