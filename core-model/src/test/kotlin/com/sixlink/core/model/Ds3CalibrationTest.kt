package com.sixlink.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Ds3CalibrationTest {

    private val calibration = Ds3Calibration()

    @Test
    fun centerNormalizesToZero() {
        assertEquals(0f, calibration.normalize(0x7F), 0.0001f)
        assertEquals(0f, calibration.normalize(0x80), 0.0001f)
    }

    @Test
    fun extremesNormalizeToMinusOneAndOne() {
        assertEquals(-1f, calibration.normalize(0x00), 0.0001f)
        assertEquals(1f, calibration.normalize(0xFF), 0.0001f)
    }

    @Test
    fun deadzoneSuppressesSmallValues() {
        assertEquals(0f, calibration.normalize(0x7F + 0x0F), 0.0001f)
        assertEquals(0f, calibration.normalize(0x7F - 0x0F), 0.0001f)
        assertTrue(calibration.normalize(0x7F + 0x20) > 0.2f)
        assertTrue(calibration.normalize(0x7F - 0x20) < -0.2f)
    }

    @Test
    fun valuesAreClampedToCenteredLimits() {
        assertEquals(1f, calibration.normalize(0x1FF), 0.0001f)
        assertEquals(-1f, calibration.normalize(-0x100), 0.0001f)
    }

    @Test
    fun customCalibrationUsesItsOwnCenterAndDeadzone() {
        val custom = Ds3Calibration(center = 0x80, min = 0x10, max = 0xF0, deadzone = 0f)
        assertEquals(0f, custom.normalize(0x80), 0.0001f)
        assertEquals(1f, custom.normalize(0xF0), 0.0001f)
        assertEquals(-1f, custom.normalize(0x10), 0.0001f)
    }
}
