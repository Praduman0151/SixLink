package com.sixlink.usb.ds3

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Ds3ControlCommandsTest {

    @Test
    fun f2GetWakesTheControllerAndReadsItsBluetoothAddress() {
        val request = Ds3ControlCommands.getDeviceInfo()

        assertEquals(0xA1, request.requestType)
        assertEquals(0x01, request.request)
        assertEquals(0x03F2, request.value)
        assertEquals(0, request.index)
        assertEquals(17, request.length)

        val data = ByteArray(17).also {
            it[4] = 0x11; it[5] = 0x22; it[6] = 0x33
            it[7] = 0x44; it[8] = 0x55; it[9] = 0x66
        }
        assertArrayEquals(
            byteArrayOf(0x11, 0x22, 0x33, 0x44, 0x55, 0x66),
            Ds3ControlCommands.deviceMacFrom(data)
        )
        assertNull(Ds3ControlCommands.deviceMacFrom(ByteArray(16)))
    }

    @Test
    fun f4SetSwitchesTheControllerToOperationalMode() {
        val request = Ds3ControlCommands.setOperational()

        assertEquals(0x21, request.requestType)
        assertEquals(0x09, request.request)
        assertEquals(0x03F4, request.value)
        assertEquals(0, request.index)
        assertArrayEquals(byteArrayOf(0x42, 0x0C, 0x00, 0x00), request.data)
        assertEquals(4, request.length)
    }

    @Test
    fun f5GetReadsThePairedHostAddress() {
        val request = Ds3ControlCommands.getHostMac()

        assertEquals(0xA1, request.requestType)
        assertEquals(0x01, request.request)
        assertEquals(0x03F5, request.value)
        assertEquals(8, request.length)

        val data = ByteArray(8).also {
            it[0] = 0x01
            it[2] = 0xAA.toByte(); it[3] = 0xBB.toByte(); it[4] = 0xCC.toByte()
            it[5] = 0xDD.toByte(); it[6] = 0xEE.toByte(); it[7] = 0xFF.toByte()
        }
        assertArrayEquals(
            byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0xDD.toByte(), 0xEE.toByte(), 0xFF.toByte()),
            Ds3ControlCommands.hostMacFrom(data)
        )
        assertNull(Ds3ControlCommands.hostMacFrom(ByteArray(7)))
    }

    @Test
    fun f5SetWritesTheHostAddressInTheSixpairLayout() {
        val mac = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06)

        val request = Ds3ControlCommands.setHostMac(mac)

        assertEquals(0x21, request.requestType)
        assertEquals(0x09, request.request)
        assertEquals(0x03F5, request.value)
        assertEquals(0, request.index)
        assertArrayEquals(byteArrayOf(0x01, 0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06), request.data)
        assertEquals(8, request.length)
    }

    @Test(expected = IllegalArgumentException::class)
    fun f5SetRejectsAMalformedAddress() {
        Ds3ControlCommands.setHostMac(ByteArray(5))
    }
}
