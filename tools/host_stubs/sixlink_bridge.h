#ifndef SIXLINK_BRIDGE_H
#define SIXLINK_BRIDGE_H
#include <stdint.h>
#include "uni.h"
typedef struct __attribute__((packed)) {
    int16_t left_x; int16_t left_y; uint8_t l2;
    int16_t right_x; int16_t right_y; uint8_t r2;
    uint8_t hat; uint16_t buttons;
} sixlink_hid_report_t;
#endif
