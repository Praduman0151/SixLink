package com.sixlink.usb.ds3

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class Ds3OutputReportTest {

    @Test
    fun defaultReportMatchesTheUsbLedAndRumbleTemplate() {
        val report = Ds3OutputReport.build()

        assertEquals(36, report.size)
        assertEquals(0x01, report[0].toInt())
        assertEquals(0x01, report[1].toInt())
        assertEquals(0xFF, report[2].toInt() and 0xFF)
        assertEquals(0x00, report[3].toInt())
        assertEquals(0xFF, report[4].toInt() and 0xFF)
        assertEquals(0x00, report[5].toInt())
        assertEquals(0x20, report[10].toInt()) // all LEDs off marker
        repeat(4) {
            val offset = 11 + it * 5
            assertArrayEquals(
                byteArrayOf(0xFF.toByte(), 0x27, 0x10, 0x00, 0x32),
                report.copyOfRange(offset, offset + 5)
            )
        }
    }

    @Test
    fun ledBitmapSetsOnlyTheRequestedLeds() {
        assertEquals(0x02, Ds3OutputReport.build(leds = Ds3OutputReport.LED_1)[10].toInt())
        assertEquals(0x04, Ds3OutputReport.build(leds = Ds3OutputReport.LED_2)[10].toInt())
        assertEquals(0x08, Ds3OutputReport.build(leds = Ds3OutputReport.LED_3)[10].toInt())
        assertEquals(0x10, Ds3OutputReport.build(leds = Ds3OutputReport.LED_4)[10].toInt())
        assertEquals(0x1E, Ds3OutputReport.build(leds = Ds3OutputReport.ALL_LEDS)[10].toInt())
    }

    @Test
    fun rumbleFieldsUseTheHidSonyOffsets() {
        val report = Ds3OutputReport.build(rightMotorOn = true, leftMotorForce = 0x80)

        assertEquals(0x01, report[3].toInt())
        assertEquals(0x80, report[5].toInt() and 0xFF)
    }

    @Test
    fun ledBitmapCoversTheDefaultTemplate() {
        val report = Ds3OutputReport.build(leds = Ds3OutputReport.LED_1)
        assertEquals(0x02, report[10].toInt())
        assertEquals(0x00, report[6].toInt())
        assertEquals(0x00, report[9].toInt())
        assertEquals(0x00, report[31].toInt())
        assertEquals(0x00, report[35].toInt())
    }
}
