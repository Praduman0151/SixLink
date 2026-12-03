package com.sixlink.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SixLinkBridgeBeaconTest {

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun parsesSixByteClassicAddress() {
        assertEquals(
            "A4:CF:12:34:56:78",
            SixLinkBridgeBeacon.parse(bytes(0xA4, 0xCF, 0x12, 0x34, 0x56, 0x78))
        )
    }

    @Test
    fun padsSingleDigitBytes() {
        assertEquals(
            "01:02:0A:0B:0C:0D",
            SixLinkBridgeBeacon.parse(bytes(0x01, 0x02, 0x0A, 0x0B, 0x0C, 0x0D))
        )
    }

    @Test
    fun rejectsWrongLength() {
        assertNull(SixLinkBridgeBeacon.parse(ByteArray(0)))
        assertNull(SixLinkBridgeBeacon.parse(bytes(1, 2, 3, 4, 5)))
        assertNull(SixLinkBridgeBeacon.parse(bytes(1, 2, 3, 4, 5, 6, 7)))
    }

    @Test
    fun rejectsAllZeroAddress() {
        assertNull(SixLinkBridgeBeacon.parse(ByteArray(6)))
    }

    @Test
    fun rejectsHciUnsetAddress() {
        assertNull(SixLinkBridgeBeacon.parse(bytes(0x02, 0, 0, 0, 0, 0)))
    }
}
