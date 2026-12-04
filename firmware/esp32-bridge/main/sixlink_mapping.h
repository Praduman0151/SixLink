#ifndef SIXLINK_MAPPING_H
#define SIXLINK_MAPPING_H

#include <stdbool.h>
#include <stdint.h>

#if defined(__has_include) && __has_include("controller/uni_gamepad.h")
#include "controller/uni_gamepad.h"
#else
#include "uni_gamepad.h"
#endif
#include "sixlink_bridge.h"

static inline int16_t sixlink_scale_axis(int32_t value) {
    int32_t scaled = value * 64;
    if (scaled < -32768) return -32768;
    if (scaled > 32767) return 32767;
    return (int16_t)scaled;
}

static inline uint8_t sixlink_scale_trigger(int32_t value) {
    if (value <= 0) return 0;
    int32_t scaled = value >> 2;
    if (scaled > 255) return 255;
    return (uint8_t)scaled;
}

static inline uint8_t sixlink_map_dpad(uint8_t dpad) {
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

static inline uint16_t sixlink_map_buttons(const uni_gamepad_t* gp) {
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

static inline sixlink_hid_report_t sixlink_neutral_report(void) {
    sixlink_hid_report_t r = {
        .left_x = 0,
        .left_y = 0,
        .l2 = 0,
        .right_x = 0,
        .right_y = 0,
        .r2 = 0,
        .hat = 8,
        .buttons = 0,
    };
    return r;
}

static inline sixlink_hid_report_t sixlink_map_gamepad(const uni_gamepad_t* gp) {
    sixlink_hid_report_t r = {
        .left_x = sixlink_scale_axis(gp->axis_x),
        .left_y = sixlink_scale_axis(gp->axis_y),
        .l2 = sixlink_scale_trigger(gp->brake),
        .right_x = sixlink_scale_axis(gp->axis_rx),
        .right_y = sixlink_scale_axis(gp->axis_ry),
        .r2 = sixlink_scale_trigger(gp->throttle),
        .hat = sixlink_map_dpad(gp->dpad),
        .buttons = sixlink_map_buttons(gp),
    };
    return r;
}

#endif  // SIXLINK_MAPPING_H
