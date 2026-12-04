#include <assert.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>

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

static void assert_bytes(const char* name, const sixlink_hid_report_t* r, const uint8_t* exp) {
    const uint8_t* got = (const uint8_t*)r;
    for (int i=0;i<13;i++) {
        if (got[i]!=exp[i]) {
            fprintf(stderr, "%s mismatch at %d got=%02x exp=%02x\n", name, i, got[i], exp[i]);
            assert(0);
        }
    }
}

int main(void) {
    assert(sizeof(sixlink_hid_report_t)==13);
    sixlink_hid_report_t n = {0,0,0,0,0,0,8,0};
    uint8_t neutral[13] = {0,0,0,0,0,0,0,0,0,0,8,0,0};
    assert_bytes("neutral", &n, neutral);

    sixlink_hid_report_t maxr = {32767,32767,255,32767,32767,255,8,0xFFFF};
    uint8_t maxb[13] = {0xFF,0x7F,0xFF,0x7F,0xFF,0xFF,0x7F,0xFF,0x7F,0xFF,0x08,0xFF,0xFF};
    assert_bytes("max", &maxr, maxb);

    sixlink_hid_report_t minr = {-32768,-32768,0,-32768,-32768,0,8,0};
    uint8_t minb[13] = {0x00,0x80,0x00,0x80,0x00,0x00,0x80,0x00,0x80,0x00,0x08,0x00,0x00};
    assert_bytes("min", &minr, minb);

    for (uint8_t hat=0; hat<=8; hat++) {
        sixlink_hid_report_t r = {0,0,0,0,0,0,hat,0};
        const uint8_t* b = (const uint8_t*)&r;
        assert(b[10] == hat);
        assert((b[10] >> 4) == 0); // upper nibble const
    }
    for (int bit=0; bit<16; bit++) {
        sixlink_hid_report_t r = {0,0,0,0,0,0,8,(uint16_t)(1u<<bit)};
        const uint8_t* b = (const uint8_t*)&r;
        uint16_t got = (uint16_t)b[11] | ((uint16_t)b[12] << 8);
        assert(got == (uint16_t)(1u<<bit));
    }

    printf("ok\n");
    return 0;
}
