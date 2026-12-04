#include <assert.h>
#include <stdbool.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>

#include "sixlink_mapping.h"

static void assert_report(const char* name, sixlink_hid_report_t got, sixlink_hid_report_t exp) {
    if (memcmp(&got, &exp, sizeof(got)) != 0) { fprintf(stderr, "%s mismatch\n", name); assert(0); }
}

int main(void) {
    uni_gamepad_t gp;
    memset(&gp, 0, sizeof(gp));
    assert_report("neutral", sixlink_map_gamepad(&gp), sixlink_neutral_report());

    gp.axis_x = 512; gp.axis_y = -512; gp.axis_rx = -512; gp.axis_ry = 512; gp.brake = 1023; gp.throttle = 1020;
    sixlink_hid_report_t n = sixlink_map_gamepad(&gp);
    assert(n.left_x == 32767 && n.left_y == -32768 && n.right_x == -32768 && n.right_y == 32767 && n.l2 == 255 && n.r2 == 255);

    gp.brake = -1; gp.throttle = 0; n = sixlink_map_gamepad(&gp);
    assert(n.l2 == 0 && n.r2 == 0);

    memset(&gp, 0, sizeof(gp));
    gp.buttons = BUTTON_A|BUTTON_B|BUTTON_X|BUTTON_Y|BUTTON_SHOULDER_L|BUTTON_SHOULDER_R|BUTTON_THUMB_L|BUTTON_THUMB_R;
    gp.misc_buttons = MISC_BUTTON_SELECT|MISC_BUTTON_START|MISC_BUTTON_SYSTEM;
    n = sixlink_map_gamepad(&gp);
    assert(n.buttons == (uint16_t)((1u<<0)|(1u<<1)|(1u<<3)|(1u<<4)|(1u<<6)|(1u<<7)|(1u<<10)|(1u<<11)|(1u<<12)|(1u<<13)|(1u<<14)));

    struct { uint8_t d; uint8_t hat; } hats[] = {
        {DPAD_UP,0},{DPAD_UP|DPAD_RIGHT,1},{DPAD_RIGHT,2},{DPAD_RIGHT|DPAD_DOWN,3},
        {DPAD_DOWN,4},{DPAD_DOWN|DPAD_LEFT,5},{DPAD_LEFT,6},{DPAD_LEFT|DPAD_UP,7},{0,8}
    };
    for (size_t i = 0; i < sizeof(hats)/sizeof(hats[0]); i++) {
        memset(&gp, 0, sizeof(gp)); gp.dpad = hats[i].d;
        n = sixlink_map_gamepad(&gp);
        assert(n.hat == hats[i].hat);
    }

    printf("ok\n");
    return 0;
}
