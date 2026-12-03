package com.sixlink.usb.ds3

/**
 * USB output report 0x01 (36 bytes), matching `struct sixaxis_output_report` in
 * hid-sony.c. Active LED/rumble control is deferred past Phase 1; the template
 * and builder exist so the constants are verified now.
 */
object Ds3OutputReport {
    const val LED_1 = 0x02
    const val LED_2 = 0x04
    const val LED_3 = 0x08
    const val LED_4 = 0x10
    const val ALL_LEDS = 0x1E
    const val ALL_OFF = 0x20

    private val TEMPLATE = byteArrayOf(
        0x01,
        0x01, 0xFF.toByte(), 0x00, 0xFF.toByte(), 0x00,
        0x00, 0x00, 0x00, 0x00,
        ALL_OFF.toByte(),
        0xFF.toByte(), 0x27, 0x10, 0x00, 0x32,
        0xFF.toByte(), 0x27, 0x10, 0x00, 0x32,
        0xFF.toByte(), 0x27, 0x10, 0x00, 0x32,
        0xFF.toByte(), 0x27, 0x10, 0x00, 0x32,
        0x00, 0x00, 0x00, 0x00, 0x00
    )

    fun build(leds: Int = 0, rightMotorOn: Boolean = false, leftMotorForce: Int = 0): ByteArray {
        val report = TEMPLATE.copyOf()
        val bitmap = leds and ALL_LEDS
        report[10] = (if (bitmap == 0) ALL_OFF else bitmap).toByte()
        report[3] = if (rightMotorOn) 0x01 else 0x00
        report[5] = leftMotorForce.coerceIn(0, 0xFF).toByte()
        return report
    }
}
