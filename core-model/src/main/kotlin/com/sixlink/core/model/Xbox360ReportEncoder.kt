package com.sixlink.core.model

import com.sixlink.core.model.Xbox360HidDescriptor.REPORT_ID
import com.sixlink.core.model.Xbox360HidDescriptor.REPORT_LENGTH

data class Xbox360State(
    val leftX: Int,
    val leftY: Int,
    val rightX: Int,
    val rightY: Int,
    val l2: Int,
    val r2: Int,
    val hat: Int,
    val buttons: Int
)

/** Packs the exact fixed-size HID input report described by [Xbox360HidDescriptor]. */
object Xbox360ReportEncoder {

    fun encode(state: Ds3State, calibration: Ds3Calibration = Ds3Calibration()): ByteArray {
        val report = ByteArray(REPORT_LENGTH)
        report[0] = REPORT_ID.toByte()
        putShort(report, 1, axis(state.leftX, calibration))
        putShort(report, 3, axis(state.leftY, calibration))
        report[5] = calibration.shapeTrigger(state.l2Pressure).toByte()
        putShort(report, 6, axis(state.rightX, calibration))
        putShort(report, 8, axis(state.rightY, calibration))
        report[10] = calibration.shapeTrigger(state.r2Pressure).toByte()
        report[11] = hat(state.buttons).toByte()
        putShort(report, 12, buttons(state.buttons))
        return report
    }

    private fun axis(raw: Int, calibration: Ds3Calibration): Int {
        val value = calibration.normalize(raw)
        return if (value < 0f) {
            (value * 32768f).toInt().coerceIn(-32768, 0)
        } else {
            (value * 32767f).toInt().coerceIn(0, 32767)
        }
    }

    private fun hat(buttons: Ds3Buttons): Int = when {
        buttons.dpadUp && buttons.dpadRight -> 1
        buttons.dpadRight && buttons.dpadDown -> 3
        buttons.dpadDown && buttons.dpadLeft -> 5
        buttons.dpadLeft && buttons.dpadUp -> 7
        buttons.dpadUp -> 0
        buttons.dpadRight -> 2
        buttons.dpadDown -> 4
        buttons.dpadLeft -> 6
        else -> 8
    }

    private fun buttons(buttons: Ds3Buttons): Int {
        var mask = 0
        fun set(bit: Int, pressed: Boolean) {
            if (pressed) mask = mask or (1 shl bit)
        }
        set(0, buttons.cross)
        set(1, buttons.circle)
        set(3, buttons.square)
        set(4, buttons.triangle)
        set(6, buttons.l1)
        set(7, buttons.r1)
        // Bits 8 and 9 stay clear: L2/R2 are the analog Z/Rz axes, and
        // Vendor_045e_Product_028e.kl does not map BTN_TL2/BTN_TR2.
        set(10, buttons.select)
        set(11, buttons.start)
        set(12, buttons.mode)
        set(13, buttons.l3)
        set(14, buttons.r3)
        return mask
    }

    private fun putShort(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value and 0xFF).toByte()
        target[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }
}

/** Inverse of [Xbox360ReportEncoder], used to feed the /dev/uinput fallback. */
object Xbox360ReportDecoder {

    fun decode(report: ByteArray): Xbox360State? {
        if (report.size != REPORT_LENGTH || report[0] != REPORT_ID.toByte()) return null
        return Xbox360State(
            leftX = shortAt(report, 1),
            leftY = shortAt(report, 3),
            rightX = shortAt(report, 6),
            rightY = shortAt(report, 8),
            l2 = report[5].toInt() and 0xFF,
            r2 = report[10].toInt() and 0xFF,
            hat = report[11].toInt() and 0x0F,
            buttons = (report[12].toInt() and 0xFF) or ((report[13].toInt() and 0xFF) shl 8)
        )
    }

    private fun shortAt(bytes: ByteArray, offset: Int): Int {
        val value = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
        return value.toShort().toInt()
    }
}
