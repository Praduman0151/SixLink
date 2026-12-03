package com.sixlink.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Ds3ReportParserTest {

    private fun report(): ByteArray = ByteArray(49).also { it[0] = 0x01 }

    @Test
    fun parsesButtonsSticksPressuresAndBattery() {
        val raw = report()
        raw[2] = 0x01.toByte() // select
        raw[3] = 0x40.toByte() // cross
        raw[4] = 0x01.toByte() // PS / mode
        raw[6] = 0x00
        raw[7] = 0xFF.toByte()
        raw[8] = 0x7F
        raw[9] = 0x80.toByte()
        raw[18] = 0xAA.toByte()
        raw[19] = 0x55
        raw[30] = 0x05

        val state = Ds3ReportParser.parse(raw)!!

        assertTrue(state.buttons.select)
        assertFalse(state.buttons.start)
        assertTrue(state.buttons.cross)
        assertFalse(state.buttons.circle)
        assertTrue(state.buttons.mode)
        assertEquals(0x00, state.leftX)
        assertEquals(0xFF, state.leftY)
        assertEquals(0x7F, state.rightX)
        assertEquals(0x80, state.rightY)
        assertEquals(0xAA, state.l2Pressure)
        assertEquals(0x55, state.r2Pressure)
        assertEquals(0x05, state.batteryRaw)
        assertArrayEquals(raw.copyOfRange(14, 26), state.pressures)
    }

    @Test
    fun parsesEveryButtonBit() {
        val raw = report()
        raw[2] = 0xFF.toByte()
        raw[3] = 0xFF.toByte()
        raw[4] = 0x01.toByte()

        val buttons = Ds3ReportParser.parse(raw)!!.buttons

        assertTrue(buttons.select)
        assertTrue(buttons.l3)
        assertTrue(buttons.r3)
        assertTrue(buttons.start)
        assertTrue(buttons.dpadUp)
        assertTrue(buttons.dpadRight)
        assertTrue(buttons.dpadDown)
        assertTrue(buttons.dpadLeft)
        assertTrue(buttons.l2)
        assertTrue(buttons.r2)
        assertTrue(buttons.l1)
        assertTrue(buttons.r1)
        assertTrue(buttons.triangle)
        assertTrue(buttons.circle)
        assertTrue(buttons.cross)
        assertTrue(buttons.square)
        assertTrue(buttons.mode)
    }

    @Test
    fun rejectsWrongLength() {
        assertNull(Ds3ReportParser.parse(ByteArray(0)))
        assertNull(Ds3ReportParser.parse(ByteArray(48).also { it[0] = 0x01 }))
        assertNull(Ds3ReportParser.parse(ByteArray(50).also { it[0] = 0x01 }))
    }

    @Test
    fun rejectsWrongReportId() {
        assertNull(Ds3ReportParser.parse(ByteArray(49)))
    }

    @Test
    fun rejectsByteOne0xFF() {
        val raw = report()
        raw[1] = 0xFF.toByte()
        assertNull(Ds3ReportParser.parse(raw))
    }

    @Test
    fun rejectsAll0xFF() {
        assertNull(Ds3ReportParser.parse(ByteArray(49) { 0xFF.toByte() }))
    }

    @Test
    fun zeroReportParsesAsAllButtonsReleased() {
        val state = Ds3ReportParser.parse(report())!!
        assertFalse(state.buttons.cross)
        assertFalse(state.buttons.circle)
        assertFalse(state.buttons.square)
        assertFalse(state.buttons.triangle)
        assertFalse(state.buttons.select)
        assertFalse(state.buttons.start)
        assertFalse(state.buttons.mode)
        assertFalse(state.buttons.dpadUp)
        assertFalse(state.buttons.dpadRight)
        assertFalse(state.buttons.dpadDown)
        assertFalse(state.buttons.dpadLeft)
        assertEquals(0, state.batteryRaw)
    }
}
