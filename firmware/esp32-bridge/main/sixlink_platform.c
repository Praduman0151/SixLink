#include "sixlink_bridge.h"

#include <inttypes.h>
#include <stdbool.h>
#include <stdint.h>
#include <string.h>

#include <ble/att_server.h>
#include <ble/gatt-service/battery_service_server.h>
#include <ble/gatt-service/hids_device.h>
#include <bluetooth_data_types.h>
#include <bt/uni_bt.h>
#include <bt/uni_bt_service.h>
#include <btstack.h>
#include <uni.h>

#include "sixlink_hogp.h"

// Matches core-model Xbox360HidDescriptor (045E:028E) byte for byte.
static const uint8_t sixlink_hid_report_map[] = {
    0x05, 0x01,        // Usage Page (Generic Desktop)
    0x09, 0x05,        // Usage (Game Pad)
    0xA1, 0x01,        // Collection (Application)
    0x85, 0x01,        //   Report ID (1)
    0x09, 0x01,        //   Usage (Pointer)
    0xA1, 0x00,        //   Collection (Physical)
    0x09, 0x30,        //     Usage (X)
    0x09, 0x31,        //     Usage (Y)
    0x16, 0x00, 0x80,  //     Logical Minimum (-32768)
    0x26, 0xFF, 0x7F,  //     Logical Maximum (32767)
    0x75, 0x10,        //     Report Size (16)
    0x95, 0x02,        //     Report Count (2)
    0x81, 0x02,        //     Input (Data,Var,Abs)
    0x09, 0x32,        //     Usage (Z) - L2 trigger
    0x15, 0x00,        //     Logical Minimum (0)
    0x26, 0xFF, 0x00,  //     Logical Maximum (255)
    0x75, 0x08,        //     Report Size (8)
    0x95, 0x01,        //     Report Count (1)
    0x81, 0x02,        //     Input (Data,Var,Abs)
    0x09, 0x33,        //     Usage (Rx)
    0x09, 0x34,        //     Usage (Ry)
    0x16, 0x00, 0x80,  //     Logical Minimum (-32768)
    0x26, 0xFF, 0x7F,  //     Logical Maximum (32767)
    0x75, 0x10,        //     Report Size (16)
    0x95, 0x02,        //     Report Count (2)
    0x81, 0x02,        //     Input (Data,Var,Abs)
    0x09, 0x35,        //     Usage (Rz) - R2 trigger
    0x15, 0x00,        //     Logical Minimum (0)
    0x26, 0xFF, 0x00,  //     Logical Maximum (255)
    0x75, 0x08,        //     Report Size (8)
    0x95, 0x01,        //     Report Count (1)
    0x81, 0x02,        //     Input (Data,Var,Abs)
    0x09, 0x39,        //     Usage (Hat switch)
    0x15, 0x00,        //     Logical Minimum (0)
    0x25, 0x07,        //     Logical Maximum (7)
    0x35, 0x00,        //     Physical Minimum (0)
    0x46, 0x3B, 0x01,  //     Physical Maximum (315)
    0x65, 0x14,        //     Unit (English Rotation)
    0x75, 0x04,        //     Report Size (4)
    0x95, 0x01,        //     Report Count (1)
    0x81, 0x42,        //     Input (Data,Var,Abs,Null)
    0x65, 0x00,        //     Unit (None)
    0x75, 0x04,        //     Report Size (4)
    0x95, 0x01,        //     Report Count (1)
    0x81, 0x03,        //     Input (Const,Var,Abs)
    0x05, 0x09,        //     Usage Page (Button)
    0x19, 0x01,        //     Usage Minimum (Button 1)
    0x29, 0x10,        //     Usage Maximum (Button 16)
    0x15, 0x00,        //     Logical Minimum (0)
    0x25, 0x01,        //     Logical Maximum (1)
    0x75, 0x01,        //     Report Size (1)
    0x95, 0x10,        //     Report Count (16)
    0x81, 0x02,        //     Input (Data,Var,Abs)
    0xC0,              //   End Collection (Physical)
    0xC0               // End Collection (Application)
};

static const char SIXLINK_ADV_NAME[] = "SixLink-Bridge";

static btstack_packet_callback_registration_t hci_event_cb;
static btstack_packet_callback_registration_t l2cap_event_cb;

static hci_con_handle_t ble_con_handle = HCI_CON_HANDLE_INVALID;
static uint8_t report_subscribed = 0;
static bool report_pending = false;
static uint8_t last_battery_pct = 100;
static sixlink_hid_report_t latest_report = {
    .left_x = 0,
    .left_y = 0,
    .l2 = 0,
    .right_x = 0,
    .right_y = 0,
    .r2 = 0,
    .hat = 8,
    .buttons = 0,
};

static int16_t scale_axis(int32_t value) {
    int32_t scaled = value * 64;
    if (scaled < -32768) return -32768;
    if (scaled > 32767) return 32767;
    return (int16_t)scaled;
}

static uint8_t scale_trigger(int32_t value) {
    if (value <= 0) return 0;
    int32_t scaled = value >> 2;
    if (scaled > 255) return 255;
    return (uint8_t)scaled;
}

static uint8_t map_dpad(uint8_t dpad) {
    bool up = (dpad & DPAD_UP) != 0;
    bool down = (dpad & DPAD_DOWN) != 0;
    bool left = (dpad & DPAD_LEFT) != 0;
    bool right = (dpad & DPAD_RIGHT) != 0;

    if (up && right) return 1;
    if (right && down) return 3;
    if (down && left) return 5;
    if (left && up) return 7;
    if (up) return 0;
    if (right) return 2;
    if (down) return 4;
    if (left) return 6;
    return 8;
}

static uint16_t map_buttons(const uni_gamepad_t* gp) {
    uint16_t mask = 0;
    if (gp->buttons & BUTTON_A) mask |= (1u << 0);
    if (gp->buttons & BUTTON_B) mask |= (1u << 1);
    if (gp->buttons & BUTTON_X) mask |= (1u << 3);
    if (gp->buttons & BUTTON_Y) mask |= (1u << 4);
    if (gp->buttons & BUTTON_SHOULDER_L) mask |= (1u << 6);
    if (gp->buttons & BUTTON_SHOULDER_R) mask |= (1u << 7);
    // Bits 8 and 9 stay clear to match Xbox360ReportEncoder / Vendor_045e_Product_028e.kl.
    if (gp->misc_buttons & MISC_BUTTON_SELECT) mask |= (1u << 10);
    if (gp->misc_buttons & MISC_BUTTON_START) mask |= (1u << 11);
    if (gp->misc_buttons & MISC_BUTTON_SYSTEM) mask |= (1u << 12);
    if (gp->buttons & BUTTON_THUMB_L) mask |= (1u << 13);
    if (gp->buttons & BUTTON_THUMB_R) mask |= (1u << 14);
    return mask;
}

static void start_ble_advertising(const bd_addr_t local_addr) {
    uint8_t adv_data[31];
    uint8_t adv_len = 0;

    // Flags: LE General Discoverable + BR/EDR Not Supported for this LE peripheral role.
    adv_data[adv_len++] = 0x02;
    adv_data[adv_len++] = BLUETOOTH_DATA_TYPE_FLAGS;
    adv_data[adv_len++] = 0x06;

    // 16-bit Service UUID: HID Service (0x1812).
    adv_data[adv_len++] = 0x03;
    adv_data[adv_len++] = BLUETOOTH_DATA_TYPE_COMPLETE_LIST_OF_16_BIT_SERVICE_CLASS_UUIDS;
    adv_data[adv_len++] = 0x12;
    adv_data[adv_len++] = 0x18;

    // Appearance: Gamepad (0x03C4).
    adv_data[adv_len++] = 0x03;
    adv_data[adv_len++] = BLUETOOTH_DATA_TYPE_APPEARANCE;
    adv_data[adv_len++] = 0xC4;
    adv_data[adv_len++] = 0x03;

    // Manufacturer Specific Data: Company 0xFFFF + 6-byte Classic BD_ADDR for SixLinkBridgeBeacon.
    adv_data[adv_len++] = 0x09;
    adv_data[adv_len++] = BLUETOOTH_DATA_TYPE_MANUFACTURER_SPECIFIC_DATA;
    adv_data[adv_len++] = SIXLINK_COMPANY_ID_LSB;
    adv_data[adv_len++] = SIXLINK_COMPANY_ID_MSB;
    memcpy(&adv_data[adv_len], local_addr, 6);
    adv_len += 6;

    uint8_t scan_rsp[31];
    uint8_t name_len = (uint8_t)(sizeof(SIXLINK_ADV_NAME) - 1);
    scan_rsp[0] = (uint8_t)(1 + name_len);
    scan_rsp[1] = BLUETOOTH_DATA_TYPE_COMPLETE_LOCAL_NAME;
    memcpy(&scan_rsp[2], SIXLINK_ADV_NAME, name_len);

    bd_addr_t null_addr = {0};
    gap_advertisements_set_params(0x0030, 0x0030, 0, 0, null_addr, 0x07, 0x00);
    gap_advertisements_set_data(adv_len, adv_data);
    gap_scan_response_set_data((uint8_t)(2 + name_len), scan_rsp);
    gap_advertisements_enable(1);
}

static void sixlink_packet_handler(uint8_t packet_type, uint16_t channel, uint8_t* packet, uint16_t size) {
    ARG_UNUSED(channel);
    ARG_UNUSED(size);

    if (packet_type != HCI_EVENT_PACKET) return;

    switch (hci_event_packet_get_type(packet)) {
        case HCI_EVENT_LE_META:
            if (hci_event_le_meta_get_subevent_code(packet) == HCI_SUBEVENT_LE_CONNECTION_COMPLETE) {
                if (hci_subevent_le_connection_complete_get_role(packet) == HCI_ROLE_SLAVE) {
                    hci_con_handle_t handle = hci_subevent_le_connection_complete_get_connection_handle(packet);
                    ble_con_handle = handle;
                    report_pending = false;
                    // Request 7.5-15 ms interval, 0 slave latency, 4s supervision timeout.
                    gap_request_connection_parameter_update(handle, 6, 12, 0, 400);
                    logi("sixlink-bridge: Android BLE central connected (handle=0x%04x)\n", handle);
                }
            }
            break;

        case HCI_EVENT_DISCONNECTION_COMPLETE:
            if (hci_event_disconnection_complete_get_connection_handle(packet) == ble_con_handle) {
                ble_con_handle = HCI_CON_HANDLE_INVALID;
                report_subscribed = 0;
                report_pending = false;
                gap_advertisements_enable(1);
                logi("sixlink-bridge: Android BLE central disconnected; advertising resumed\n");
            }
            break;

        case HCI_EVENT_HIDS_META:
            switch (hci_event_hids_meta_get_subevent_code(packet)) {
                case HIDS_SUBEVENT_INPUT_REPORT_ENABLE:
                    ble_con_handle = hids_subevent_input_report_enable_get_con_handle(packet);
                    report_subscribed = hids_subevent_input_report_enable_get_enable(packet);
                    logi("sixlink-bridge: HID input notifications %s (handle=0x%04x)\n",
                         report_subscribed ? "enabled" : "disabled", ble_con_handle);
                    break;

                case HIDS_SUBEVENT_CAN_SEND_NOW: {
                    report_pending = false;
                    hci_con_handle_t handle = hids_subevent_can_send_now_get_con_handle(packet);
                    if (handle != HCI_CON_HANDLE_INVALID && report_subscribed) {
                        hids_device_send_input_report_for_id(
                            handle,
                            SIXLINK_HID_REPORT_ID,
                            (const uint8_t*)&latest_report,
                            sizeof(latest_report)
                        );
                    }
                    break;
                }

                default:
                    break;
            }
            break;

        default:
            break;
    }
}

static void sixlink_init(int argc, const char** argv) {
    ARG_UNUSED(argc);
    ARG_UNUSED(argv);

    // Ensure Bluepad32's own BLE config GATT server stays disabled so our
    // Xbox 360 HOGP GATT database owns att_server_init().
    uni_bt_service_set_enabled(false);
    logi("sixlink-bridge: platform init()\n");
}

static void sixlink_on_init_complete(void) {
    uni_bt_service_set_enabled(false);

    // Accept Classic BT connections from any DS3 already SixPaired to this BD_ADDR.
    uni_bt_allow_incoming_connections(true);
    uni_bt_start_scanning_and_autoconnect_unsafe();

    bd_addr_t local_addr = {0};
    uni_bt_get_local_bd_addr_safe(local_addr);
    logi("sixlink-bridge: Classic BD_ADDR for SixPair 0xF5 = %s\n", bd_addr_to_str(local_addr));

    // Configure Security Manager for Android BLE HOGP Just Works + bonding.
    sm_set_io_capabilities(IO_CAPABILITY_NO_INPUT_NO_OUTPUT);
    sm_set_authentication_requirements(SM_AUTHREQ_SECURE_CONNECTION | SM_AUTHREQ_BONDING);

    att_server_init(profile_data, NULL, NULL);
    battery_service_server_init(last_battery_pct);
    hids_device_init(0, sixlink_hid_report_map, sizeof(sixlink_hid_report_map));

    hci_event_cb.callback = &sixlink_packet_handler;
    hci_add_event_handler(&hci_event_cb);

    l2cap_event_cb.callback = &sixlink_packet_handler;
    l2cap_add_event_handler(&l2cap_event_cb);

    hids_device_register_packet_handler(&sixlink_packet_handler);

    start_ble_advertising(local_addr);
    logi("sixlink-bridge: BLE HOGP service live as '%s'\n", SIXLINK_ADV_NAME);
}

static uni_error_t sixlink_on_device_discovered(bd_addr_t addr, const char* name, uint16_t cod, uint8_t rssi) {
    ARG_UNUSED(addr);
    ARG_UNUSED(name);
    ARG_UNUSED(cod);
    ARG_UNUSED(rssi);
    return UNI_ERROR_SUCCESS;
}

static void sixlink_on_device_connected(uni_hid_device_t* d) {
    logi("sixlink-bridge: controller connected: %p\n", d);
}

static void sixlink_on_device_disconnected(uni_hid_device_t* d) {
    logi("sixlink-bridge: controller disconnected: %p\n", d);
    latest_report.left_x = 0;
    latest_report.left_y = 0;
    latest_report.l2 = 0;
    latest_report.right_x = 0;
    latest_report.right_y = 0;
    latest_report.r2 = 0;
    latest_report.hat = 8;
    latest_report.buttons = 0;
    if (ble_con_handle != HCI_CON_HANDLE_INVALID && report_subscribed && !report_pending) {
        report_pending = true;
        hids_device_request_can_send_now_event(ble_con_handle);
    }
}

static uni_error_t sixlink_on_device_ready(uni_hid_device_t* d) {
    logi("sixlink-bridge: controller ready: %p\n", d);
    if (d && d->report_parser.set_player_leds) {
        d->report_parser.set_player_leds(d, 0x01);
    }
    return UNI_ERROR_SUCCESS;
}

static void sixlink_on_controller_data(uni_hid_device_t* d, uni_controller_t* ctl) {
    ARG_UNUSED(d);
    if (!ctl || ctl->klass != UNI_CONTROLLER_CLASS_GAMEPAD) return;

    const uni_gamepad_t* gp = &ctl->gamepad;
    sixlink_hid_report_t next = {
        .left_x = scale_axis(gp->axis_x),
        .left_y = scale_axis(gp->axis_y),
        .l2 = scale_trigger(gp->brake),
        .right_x = scale_axis(gp->axis_rx),
        .right_y = scale_axis(gp->axis_ry),
        .r2 = scale_trigger(gp->throttle),
        .hat = map_dpad(gp->dpad),
        .buttons = map_buttons(gp),
    };

    if (ctl->battery > 0) {
        uint8_t pct = (uint8_t)((ctl->battery * 100u) / 255u);
        if (pct != last_battery_pct) {
            last_battery_pct = pct;
            battery_service_server_set_battery_value(pct);
        }
    }

    if (memcmp(&next, &latest_report, sizeof(next)) == 0) return;
    latest_report = next;

    if (ble_con_handle != HCI_CON_HANDLE_INVALID && report_subscribed && !report_pending) {
        report_pending = true;
        hids_device_request_can_send_now_event(ble_con_handle);
    }
}

static const uni_property_t* sixlink_get_property(uni_property_idx_t idx) {
    ARG_UNUSED(idx);
    return NULL;
}

static void sixlink_on_oob_event(uni_platform_oob_event_t event, void* data) {
    ARG_UNUSED(event);
    ARG_UNUSED(data);
}

struct uni_platform* get_sixlink_platform(void) {
    static struct uni_platform plat = {
        .name = "SixLink BLE-HID Bridge",
        .init = sixlink_init,
        .on_init_complete = sixlink_on_init_complete,
        .on_device_discovered = sixlink_on_device_discovered,
        .on_device_connected = sixlink_on_device_connected,
        .on_device_disconnected = sixlink_on_device_disconnected,
        .on_device_ready = sixlink_on_device_ready,
        .on_controller_data = sixlink_on_controller_data,
        .get_property = sixlink_get_property,
        .on_oob_event = sixlink_on_oob_event,
    };
    return &plat;
}
