package com.sixlink.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SixLinkRelayProtocolTest {

    @Test
    fun `round-trips all buttons sticks triggers and battery`() {
        val state = Ds3State(
            buttons = Ds3Buttons(
                select = true,
                start = true,
                mode = true,
                l1 = true,
                r1 = true,
                l2 = true,
                r2 = true,
                l3 = true,
                r3 = true,
                cross = true,
                circle = true,
                square = true,
                triangle = true,
                dpadUp = true,
                dpadDown = true,
                dpadLeft = true,
                dpadRight = true
            ),
            leftX = 12,
            leftY = 240,
            rightX = 0x80,
            rightY = 255,
            l2Pressure = 180,
            r2Pressure = 255,
            pressures = ByteArray(12),
            batteryRaw = 0,
            raw = ByteArray(49)
        )

        val encoded = SixLinkRelayProtocol.encode(
            state = state,
            sequence = 0x01020304L,
            flags = SixLinkRelayProtocol.FLAG_ACTIVE_INPUT,
            batteryPercent = 85
        )
        assertEquals(SixLinkRelayProtocol.PACKET_SIZE, encoded.size)

        val decoded = SixLinkRelayProtocol.parse(encoded, encoded.size)
        assertNotNull(decoded)
        decoded!!
        assertEquals(0x01020304L, decoded.sequence)
        assertEquals(SixLinkRelayProtocol.FLAG_ACTIVE_INPUT, decoded.flags)
        assertEquals(85, decoded.batteryPercent)
        assertEquals(state.buttons, decoded.state.buttons)
        assertEquals(12, decoded.state.leftX)
        assertEquals(240, decoded.state.leftY)
        assertEquals(0x80, decoded.state.rightX)
        assertEquals(255, decoded.state.rightY)
        assertEquals(180, decoded.state.l2Pressure)
        assertEquals(255, decoded.state.r2Pressure)
    }

    @Test
    fun `rejects bad magic and short packets`() {
        val valid = SixLinkRelayProtocol.encode(SixLinkRelayProtocol.neutralState(), 1L)
        assertNull(SixLinkRelayProtocol.parse(valid, SixLinkRelayProtocol.PACKET_SIZE - 1))
        assertNull(SixLinkRelayProtocol.parse(ByteArray(10), 10))

        val badMagic = valid.copyOf()
        badMagic[0] = 'X'.code.toByte()
        assertNull(SixLinkRelayProtocol.parse(badMagic, badMagic.size))
    }

    @Test
    fun `rejects stale or duplicate sequences and handles uint32 wrap-around`() {
        assertTrue(SixLinkRelayProtocol.isNewerSequence(0L, -1L))
        assertTrue(SixLinkRelayProtocol.isNewerSequence(2L, 1L))
        assertFalse(SixLinkRelayProtocol.isNewerSequence(2L, 2L))
        assertFalse(SixLinkRelayProtocol.isNewerSequence(1L, 2L))

        // Wrap-around across 0xFFFFFFFF -> 0x00000002
        assertTrue(SixLinkRelayProtocol.isNewerSequence(2L, 0xFFFF_FFFEAL and 0xFFFF_FFFFL))
        assertFalse(SixLinkRelayProtocol.isNewerSequence(0xFFFF_FFFEL, 2L))
    }
}
