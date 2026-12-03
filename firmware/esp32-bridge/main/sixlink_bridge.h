#ifndef SIXLINK_BRIDGE_H
#define SIXLINK_BRIDGE_H

#include <stdint.h>
#include <uni.h>

#ifdef __cplusplus
extern "C" {
#endif

#define SIXLINK_COMPANY_ID_LSB 0xFF
#define SIXLINK_COMPANY_ID_MSB 0xFF
#define SIXLINK_HID_REPORT_ID  0x01

/**
 * Matches core-model Xbox360HidDescriptor (excluding the Report ID byte, which
 * BTstack transmits separately via hids_device_send_input_report_for_id).
 */
typedef struct __attribute__((packed)) {
    int16_t left_x;
    int16_t left_y;
    uint8_t l2;
    int16_t right_x;
    int16_t right_y;
    uint8_t r2;
    uint8_t hat;
    uint16_t buttons;
} sixlink_hid_report_t;

_Static_assert(sizeof(sixlink_hid_report_t) == 13, "HID report payload must be 13 bytes");

struct uni_platform* get_sixlink_platform(void);

#ifdef __cplusplus
}
#endif

#endif  // SIXLINK_BRIDGE_H
