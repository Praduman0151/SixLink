package com.sixlink.core.model

import com.sixlink.core.model.Ds3UsbLayout.BATTERY_INDEX
import com.sixlink.core.model.Ds3UsbLayout.BUTTONS_INDEX
import com.sixlink.core.model.Ds3UsbLayout.INVALID_RESERVED
import com.sixlink.core.model.Ds3UsbLayout.L2_PRESSURE_INDEX
import com.sixlink.core.model.Ds3UsbLayout.LEFT_X_INDEX
import com.sixlink.core.model.Ds3UsbLayout.LEFT_Y_INDEX
import com.sixlink.core.model.Ds3UsbLayout.PRESSURES_INDEX
import com.sixlink.core.model.Ds3UsbLayout.PRESSURES_LENGTH
import com.sixlink.core.model.Ds3UsbLayout.R2_PRESSURE_INDEX
import com.sixlink.core.model.Ds3UsbLayout.REPORT_ID
import com.sixlink.core.model.Ds3UsbLayout.REPORT_ID_INDEX
import com.sixlink.core.model.Ds3UsbLayout.REPORT_LENGTH
import com.sixlink.core.model.Ds3UsbLayout.RESERVED_INDEX
import com.sixlink.core.model.Ds3UsbLayout.RIGHT_X_INDEX
import com.sixlink.core.model.Ds3UsbLayout.RIGHT_Y_INDEX

object Ds3ReportParser {

    fun parse(report: ByteArray): Ds3State? {
        if (report.size != REPORT_LENGTH) return null
        if (report[REPORT_ID_INDEX] != REPORT_ID.toByte()) return null
        if (report[RESERVED_INDEX] == INVALID_RESERVED.toByte()) return null
        if (report.all { it == 0xFF.toByte() }) return null

        val b2 = report[BUTTONS_INDEX].toInt() and 0xFF
        val b3 = report[BUTTONS_INDEX + 1].toInt() and 0xFF
        val b4 = report[BUTTONS_INDEX + 2].toInt() and 0xFF

        return Ds3State(
            buttons = Ds3Buttons(
                select = b2 and 0x01 != 0,
                l3 = b2 and 0x02 != 0,
                r3 = b2 and 0x04 != 0,
                start = b2 and 0x08 != 0,
                dpadUp = b2 and 0x10 != 0,
                dpadRight = b2 and 0x20 != 0,
                dpadDown = b2 and 0x40 != 0,
                dpadLeft = b2 and 0x80 != 0,
                l2 = b3 and 0x01 != 0,
                r2 = b3 and 0x02 != 0,
                l1 = b3 and 0x04 != 0,
                r1 = b3 and 0x08 != 0,
                triangle = b3 and 0x10 != 0,
                circle = b3 and 0x20 != 0,
                cross = b3 and 0x40 != 0,
                square = b3 and 0x80 != 0,
                mode = b4 and 0x01 != 0
            ),
            leftX = report[LEFT_X_INDEX].toInt() and 0xFF,
            leftY = report[LEFT_Y_INDEX].toInt() and 0xFF,
            rightX = report[RIGHT_X_INDEX].toInt() and 0xFF,
            rightY = report[RIGHT_Y_INDEX].toInt() and 0xFF,
            l2Pressure = report[L2_PRESSURE_INDEX].toInt() and 0xFF,
            r2Pressure = report[R2_PRESSURE_INDEX].toInt() and 0xFF,
            pressures = report.copyOfRange(PRESSURES_INDEX, PRESSURES_INDEX + PRESSURES_LENGTH),
            batteryRaw = report[BATTERY_INDEX].toInt() and 0xFF,
            raw = report.copyOf(REPORT_LENGTH)
        )
    }
}
