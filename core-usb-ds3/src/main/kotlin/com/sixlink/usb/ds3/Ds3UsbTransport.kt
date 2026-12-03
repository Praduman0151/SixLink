package com.sixlink.usb.ds3

import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.util.Log
import com.sixlink.core.model.EndpointPlan

/**
 * Blocking USB transport for one claimed DS3 HID interface. The caller owns the
 * coroutine and calls [close] exactly once when it stops.
 */
class Ds3UsbTransport private constructor(
    private val connection: UsbDeviceConnection,
    private val usbInterface: UsbInterface,
    private val inEndpoint: UsbEndpoint,
    private val outEndpoint: UsbEndpoint?
) {
    /**
     * F2 GET is the USB wake; F5 GET and F4 SET are sent for clones but are not
     * fatal on their own.
     */
    fun wake(): Boolean {
        if (transfer(Ds3ControlCommands.getDeviceInfo()) == null) return false
        if (transfer(Ds3ControlCommands.getHostMac()) == null) {
            Log.w(TAG, "0xF5 GET failed; continuing")
        }
        if (transfer(Ds3ControlCommands.setOperational()) == null) {
            Log.w(TAG, "0xF4 SET failed; continuing")
        }
        return true
    }

    /** Returns a full 49-byte report, or null when no data arrived in time. */
    fun read(timeoutMs: Int = 1000): ByteArray? {
        val buffer = ByteArray(BUFFER_SIZE)
        val length = connection.bulkTransfer(inEndpoint, buffer, buffer.size, timeoutMs)
        return if (length > 0) buffer.copyOf(length) else null
    }

    fun writeOutput(report: ByteArray): Boolean {
        val endpoint = outEndpoint
        return if (endpoint != null) {
            connection.bulkTransfer(endpoint, report, report.size, TIMEOUT_MS) == report.size
        } else {
            val command = ControlTransfer(
                Ds3ControlCommands.REQUEST_TYPE_OUT,
                Ds3ControlCommands.REQUEST_SET_REPORT,
                Ds3ControlCommands.REPORT_OUTPUT_01,
                0,
                report
            )
            transfer(command) != null
        }
    }

    /** Sixpair, with the read-back verification the USB path needs. */
    fun pairHostMac(hostMac: ByteArray): Boolean {
        val set = Ds3ControlCommands.setHostMac(hostMac)
        if (transfer(set) == null) return false
        val readBack = transfer(Ds3ControlCommands.getHostMac()) ?: return false
        return Ds3ControlCommands.hostMacFrom(readBack)?.contentEquals(hostMac) == true
    }

    fun deviceMac(): String? {
        val report = transfer(Ds3ControlCommands.getDeviceInfo()) ?: return null
        return Ds3ControlCommands.deviceMacFrom(report)?.let(Ds3MacAddress::format)
    }

    fun hostMac(): String? {
        val report = transfer(Ds3ControlCommands.getHostMac()) ?: return null
        return Ds3ControlCommands.hostMacFrom(report)?.let(Ds3MacAddress::format)
    }

    fun close() {
        runCatching { connection.releaseInterface(usbInterface) }
        runCatching { connection.close() }
    }

    private fun transfer(command: ControlTransfer): ByteArray? {
        val data = command.data.copyOf(command.length)
        val result = connection.controlTransfer(
            command.requestType,
            command.request,
            command.value,
            command.index,
            data,
            command.length,
            TIMEOUT_MS
        )
        return if (result < 0) null else data
    }

    companion object {
        private const val TAG = "Ds3UsbTransport"
        private const val TIMEOUT_MS = 1000
        private const val BUFFER_SIZE = 64

        fun open(connection: UsbDeviceConnection, device: UsbDevice, plan: EndpointPlan): Ds3UsbTransport? {
            for (index in 0 until device.interfaceCount) {
                val usbInterface = device.getInterface(index)
                var inEndpoint: UsbEndpoint? = null
                var outEndpoint: UsbEndpoint? = null
                val plannedOut = plan.outEndpoint
                for (endpointIndex in 0 until usbInterface.endpointCount) {
                    val endpoint = usbInterface.getEndpoint(endpointIndex)
                    if (endpoint.address == plan.inEndpoint.address) inEndpoint = endpoint
                    if (plannedOut != null && endpoint.address == plannedOut.address) outEndpoint = endpoint
                }
                if (inEndpoint != null && connection.claimInterface(usbInterface, true)) {
                    return Ds3UsbTransport(connection, usbInterface, inEndpoint, outEndpoint)
                }
            }
            return null
        }
    }
}
