package com.sixlink.usb.ds3

/** One USB control transfer, kept free of Android types so it can be unit tested. */
data class ControlTransfer(
    val requestType: Int,
    val request: Int,
    val value: Int,
    val index: Int,
    val data: ByteArray,
    val length: Int = data.size
)

object Ds3ControlCommands {
    const val REQUEST_TYPE_IN = 0xA1
    const val REQUEST_TYPE_OUT = 0x21
    const val REQUEST_GET_REPORT = 0x01
    const val REQUEST_SET_REPORT = 0x09

    const val REPORT_F2 = 0x03F2
    const val REPORT_F4 = 0x03F4
    const val REPORT_F5 = 0x03F5
    const val REPORT_OUTPUT_01 = 0x0201

    const val F2_LENGTH = 17
    const val F5_LENGTH = 8

    /** GET feature 0xF2: wakes the controller; its own Bluetooth MAC is at bytes 4..9. */
    fun getDeviceInfo(): ControlTransfer =
        ControlTransfer(REQUEST_TYPE_IN, REQUEST_GET_REPORT, REPORT_F2, 0, ByteArray(F2_LENGTH))

    /** SET feature 0xF4: switches the controller to operational mode. */
    fun setOperational(): ControlTransfer =
        ControlTransfer(REQUEST_TYPE_OUT, REQUEST_SET_REPORT, REPORT_F4, 0, byteArrayOf(0x42, 0x0C, 0x00, 0x00))

    /** GET feature 0xF5: current sixpair host address, at bytes 2..7. */
    fun getHostMac(): ControlTransfer =
        ControlTransfer(REQUEST_TYPE_IN, REQUEST_GET_REPORT, REPORT_F5, 0, ByteArray(F5_LENGTH))

    /** SET feature 0xF5: pairs the controller with [hostMac] (sixpair layout). */
    fun setHostMac(hostMac: ByteArray): ControlTransfer {
        require(hostMac.size == 6) { "host MAC must be 6 bytes" }
        val data = ByteArray(F5_LENGTH)
        data[0] = 0x01
        hostMac.copyInto(data, 2)
        return ControlTransfer(REQUEST_TYPE_OUT, REQUEST_SET_REPORT, REPORT_F5, 0, data)
    }

    fun deviceMacFrom(report: ByteArray): ByteArray? =
        if (report.size == F2_LENGTH) report.copyOfRange(4, 10) else null

    fun hostMacFrom(report: ByteArray): ByteArray? =
        if (report.size == F5_LENGTH) report.copyOfRange(2, 8) else null
}
