#ifndef UNI_GAMEPAD_H
#define UNI_GAMEPAD_H
#include <stdint.h>
#define BIT(n) (1u << (n))
enum { DPAD_UP = BIT(0), DPAD_DOWN = BIT(1), DPAD_RIGHT = BIT(2), DPAD_LEFT = BIT(3) };
enum {
    BUTTON_A = BIT(0), BUTTON_B = BIT(1), BUTTON_X = BIT(2), BUTTON_Y = BIT(3),
    BUTTON_SHOULDER_L = BIT(4), BUTTON_SHOULDER_R = BIT(5), BUTTON_TRIGGER_L = BIT(6), BUTTON_TRIGGER_R = BIT(7),
    BUTTON_THUMB_L = BIT(8), BUTTON_THUMB_R = BIT(9),
};
enum { MISC_BUTTON_SYSTEM = BIT(0), MISC_BUTTON_SELECT = BIT(1), MISC_BUTTON_START = BIT(2), MISC_BUTTON_CAPTURE = BIT(3) };
typedef struct { uint8_t dpad; int32_t axis_x, axis_y, axis_rx, axis_ry; int32_t brake, throttle; uint16_t buttons; uint8_t misc_buttons; float gyro[3]; float accel[3]; } uni_gamepad_t;
#endif
