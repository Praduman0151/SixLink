package com.sixlink.usb.ds3

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Ds3MacAddressTest {

    @Test
    fun parsesColonSeparatedMac() {
        assertArrayEquals(
            byteArrayOf(0xA4.toByte(), 0x15, 0x66, 0x00, 0x11, 0x22),
            Ds3MacAddress.parse("A4:15:66:00:11:22")
        )
    }

    @Test
    fun parsesLowercaseAndDashedInput() {
        assertArrayEquals(
            byteArrayOf(0xA4.toByte(), 0x15, 0x66, 0x00, 0x11, 0x22),
            Ds3MacAddress.parse(" a4-15-66-00-11-22 ")
        )
    }

    @Test
    fun rejectsMalformedInput() {
        assertNull(Ds3MacAddress.parse(""))
        assertNull(Ds3MacAddress.parse("A4:15:66:00:11"))
        assertNull(Ds3MacAddress.parse("A4:15:66:00:11:22:33"))
        assertNull(Ds3MacAddress.parse("A4:15:66:00:11:ZZ"))
        assertNull(Ds3MacAddress.parse("A4:15:6:00:11:22"))
    }

    @Test
    fun rejectsAllZeroAndBroadcastLocalPlaceholder() {
        assertNull(Ds3MacAddress.parse("00:00:00:00:00:00"))
        assertNull(Ds3MacAddress.parse("02:00:00:00:00:00"))
    }

    @Test
    fun formatsWithUppercaseHex() {
        assertEquals(
            "A4:15:66:00:11:22",
            Ds3MacAddress.format(byteArrayOf(0xA4.toByte(), 0x15, 0x66, 0x00, 0x11, 0x22))
        )
    }
}
