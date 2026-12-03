package com.sixlink.core.model

/** Verified offsets of the 49-byte USB report used by the DualShock 3 (hid-sony.c). */
object Ds3UsbLayout {
    const val REPORT_ID = 0x01
    const val REPORT_LENGTH = 49
    const val REPORT_ID_INDEX = 0
    const val RESERVED_INDEX = 1
    const val INVALID_RESERVED = 0xFF

    const val BUTTONS_INDEX = 2
    const val LEFT_X_INDEX = 6
    const val LEFT_Y_INDEX = 7
    const val RIGHT_X_INDEX = 8
    const val RIGHT_Y_INDEX = 9

    const val PRESSURES_INDEX = 14
    const val PRESSURES_LENGTH = 12
    const val L2_PRESSURE_INDEX = 18
    const val R2_PRESSURE_INDEX = 19

    const val BATTERY_INDEX = 30
}
