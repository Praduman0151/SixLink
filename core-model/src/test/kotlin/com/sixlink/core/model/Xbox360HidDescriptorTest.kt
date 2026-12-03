package com.sixlink.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Xbox360HidDescriptorTest {

    @Test
    fun identityMatchesTheXbox360Keylayout() {
        assertEquals(0x045E, Xbox360HidDescriptor.VENDOR_ID)
        assertEquals(0x028E, Xbox360HidDescriptor.PRODUCT_ID)
        assertEquals(0x03, Xbox360HidDescriptor.BUS_USB)
    }

    @Test
    fun reportLengthMatchesTheDescriptor() {
        assertEquals(0x01, Xbox360HidDescriptor.REPORT_ID)
        assertEquals(14, Xbox360HidDescriptor.REPORT_LENGTH)
    }

    @Test
    fun descriptorIsAStandardGamepadWithHatAndSixteenButtons() {
        val bytes = Xbox360HidDescriptor.bytes

        assertTrue(bytes.size > 60)
        assertArrayEquals(
            byteArrayOf(0x05, 0x01, 0x09, 0x05, 0xA1.toByte(), 0x01, 0x85.toByte(), 0x01),
            bytes.copyOfRange(0, 8)
        )
        assertUsage(bytes, 0x30) // X
        assertUsage(bytes, 0x31) // Y
        assertUsage(bytes, 0x32) // Z (L2)
        assertUsage(bytes, 0x33) // Rx
        assertUsage(bytes, 0x34) // Ry
        assertUsage(bytes, 0x35) // Rz (R2)
        assertUsage(bytes, 0x39) // Hat switch
        assertArrayEquals(
            byteArrayOf(0x19, 0x01, 0x29, 0x10),
            find(bytes, byteArrayOf(0x19, 0x01, 0x29, 0x10))!!
        )
        assertEquals(0xC0.toByte(), bytes.last())
    }

    @Test
    fun sticksAreSixteenBitAndTriggersAreEightBit() {
        val bytes = Xbox360HidDescriptor.bytes
        assertEquals(2, count(bytes, byteArrayOf(0x16, 0x00, 0x80.toByte())))
        assertEquals(2, count(bytes, byteArrayOf(0x26, 0xFF.toByte(), 0x00)))
        assertEquals(2, count(bytes, byteArrayOf(0x75.toByte(), 0x08)))
    }

    private fun assertUsage(bytes: ByteArray, usage: Int) {
        assertTrue("missing usage 0x${usage.toString(16)}", find(bytes, byteArrayOf(0x09, usage.toByte())) != null)
    }

    private fun find(source: ByteArray, needle: ByteArray): ByteArray? {
        for (i in 0..source.size - needle.size) {
            var match = true
            for (j in needle.indices) {
                if (source[i + j] != needle[j]) {
                    match = false
                    break
                }
            }
            if (match) return source.copyOfRange(i, i + needle.size)
        }
        return null
    }

    private fun count(source: ByteArray, needle: ByteArray): Int {
        var found = 0
        for (i in 0..source.size - needle.size) {
            var match = true
            for (j in needle.indices) {
                if (source[i + j] != needle[j]) {
                    match = false
                    break
                }
            }
            if (match) found++
        }
        return found
    }
}
