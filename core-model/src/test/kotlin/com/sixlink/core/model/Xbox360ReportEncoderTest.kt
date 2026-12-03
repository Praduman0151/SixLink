package com.sixlink.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Xbox360ReportEncoderTest {

    private val calibration = Ds3Calibration(deadzone = 0f)

    @Test
    fun neutralReportHasCenteredSticksNeutralHatAndNoButtons() {
        val report = encode(state())

        assertEquals(14, report.size)
        assertEquals(0x01, report[0].toInt())
        assertEquals(0, report[1].toInt())
        assertEquals(0, report[2].toInt())
        assertEquals(0, report[3].toInt())
        assertEquals(0, report[4].toInt())
        assertEquals(0, report[5].toInt())
        assertEquals(0, report[6].toInt())
        assertEquals(0, report[7].toInt())
        assertEquals(0, report[8].toInt())
        assertEquals(0, report[9].toInt())
        assertEquals(0, report[10].toInt())
        assertEquals(8, report[11].toInt())
        assertEquals(0, report[12].toInt())
        assertEquals(0, report[13].toInt())
    }

    @Test
    fun sticksUseLittleEndianSixteenBitSignedValues() {
        val leftMin = encode(state(leftX = 0x00, leftY = 0xFF))
        assertArrayEquals(byteArrayOf(0x00, 0x80.toByte()), leftMin.copyOfRange(1, 3))
        assertArrayEquals(byteArrayOf(0xFF.toByte(), 0x7F), leftMin.copyOfRange(3, 5))

        val leftMax = encode(state(leftX = 0xFF, leftY = 0x00))
        assertArrayEquals(byteArrayOf(0xFF.toByte(), 0x7F), leftMax.copyOfRange(1, 3))
        assertArrayEquals(byteArrayOf(0x00, 0x80.toByte()), leftMax.copyOfRange(3, 5))

        val right = encode(state(rightX = 0x00, rightY = 0xFF))
        assertArrayEquals(byteArrayOf(0x00, 0x80.toByte()), right.copyOfRange(6, 8))
        assertArrayEquals(byteArrayOf(0xFF.toByte(), 0x7F), right.copyOfRange(8, 10))
    }

    @Test
    fun triggersAreEightBitSingleBytesInDescriptorOrder() {
        val report = encode(state(l2 = 0xAA, r2 = 0x55))
        assertEquals(0xAA.toByte(), report[5])
        assertEquals(0x55.toByte(), report[10])
    }

    @Test
    fun faceButtonsMapToTheXboxButtonBits() {
        assertEquals(0x01, encode(state(buttons = Ds3Buttons(cross = true)))[12].toInt())
        assertEquals(0x02, encode(state(buttons = Ds3Buttons(circle = true)))[12].toInt())
        assertEquals(0x08, encode(state(buttons = Ds3Buttons(square = true)))[12].toInt())
        assertEquals(0x10, encode(state(buttons = Ds3Buttons(triangle = true)))[12].toInt())
    }

    @Test
    fun shoulderStartSelectModeAndStickClicksMapToTheXboxButtonBits() {
        val report = encode(
            state(
                buttons = Ds3Buttons(
                    l1 = true, r1 = true, l2 = true, r2 = true,
                    select = true, start = true, mode = true, l3 = true, r3 = true
                )
            )
        )

        assertEquals(0xC0, report[12].toInt() and 0xFF) // L1 bit 6, R1 bit 7
        assertEquals(0x7F, report[13].toInt() and 0xFF) // L2 0, R2 1, Select 2, Start 3, Mode 4, L3 5, R3 6
    }

    @Test
    fun dpadUsesStandardHatValues() {
        assertEquals(0, encode(state(buttons = Ds3Buttons(dpadUp = true)))[11].toInt())
        assertEquals(1, encode(state(buttons = Ds3Buttons(dpadUp = true, dpadRight = true)))[11].toInt())
        assertEquals(2, encode(state(buttons = Ds3Buttons(dpadRight = true)))[11].toInt())
        assertEquals(3, encode(state(buttons = Ds3Buttons(dpadDown = true, dpadRight = true)))[11].toInt())
        assertEquals(4, encode(state(buttons = Ds3Buttons(dpadDown = true)))[11].toInt())
        assertEquals(5, encode(state(buttons = Ds3Buttons(dpadDown = true, dpadLeft = true)))[11].toInt())
        assertEquals(6, encode(state(buttons = Ds3Buttons(dpadLeft = true)))[11].toInt())
        assertEquals(7, encode(state(buttons = Ds3Buttons(dpadUp = true, dpadLeft = true)))[11].toInt())
        assertEquals(8, encode(state())[11].toInt())
    }

    @Test
    fun encoderAndDecoderRoundTrip() {
        val original = state(
            buttons = Ds3Buttons(cross = true, square = true, l1 = true, select = true, mode = true, l3 = true),
            leftX = 0x20,
            leftY = 0xE0.toInt(),
            rightX = 0x40,
            rightY = 0xC0.toInt(),
            l2 = 0x11,
            r2 = 0x22
        )

        val encoded = encode(original)
        val decoded = Xbox360ReportDecoder.decode(encoded)

        assertNotNull(decoded)
        assertEquals(readShort(encoded, 1), decoded!!.leftX)
        assertEquals(readShort(encoded, 3), decoded.leftY)
        assertEquals(readShort(encoded, 6), decoded.rightX)
        assertEquals(readShort(encoded, 8), decoded.rightY)
        assertTrue(decoded.leftX < 0)
        assertTrue(decoded.leftY > 0)
        assertTrue(decoded.rightX < 0)
        assertTrue(decoded.rightY > 0)
        assertEquals(0x11, decoded.l2)
        assertEquals(0x22, decoded.r2)
        assertEquals(0x49, decoded.buttons and 0xFF)
    }

    @Test
    fun decoderRejectsWrongLengthOrReportId() {
        assertNull(Xbox360ReportDecoder.decode(ByteArray(13)))
        assertNull(Xbox360ReportDecoder.decode(ByteArray(14)))
    }

    private fun encode(state: Ds3State): ByteArray =
        Xbox360ReportEncoder.encode(state, calibration)

    private fun readShort(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)).toShort().toInt()

    private fun state(
        buttons: Ds3Buttons = Ds3Buttons(),
        leftX: Int = 0x7F,
        leftY: Int = 0x7F,
        rightX: Int = 0x7F,
        rightY: Int = 0x7F,
        l2: Int = 0,
        r2: Int = 0
    ): Ds3State = Ds3State(
        buttons = buttons,
        leftX = leftX,
        leftY = leftY,
        rightX = rightX,
        rightY = rightY,
        l2Pressure = l2,
        r2Pressure = r2,
        pressures = ByteArray(12),
        batteryRaw = 0,
        raw = ByteArray(49)
    )
}
