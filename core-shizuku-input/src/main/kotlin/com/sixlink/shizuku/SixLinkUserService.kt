package com.sixlink.shizuku

import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.SystemClock
import android.util.Log
import com.sixlink.core.model.Xbox360HidDescriptor

/**
 * Runs inside Shizuku's shell process (UID 2000), the only place where
 * /dev/uhid and /dev/uinput are expected to be writable. Not in the manifest.
 */
class SixLinkUserService : Binder() {
    private var uhidFd = -1
    private var uinputFd = -1

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code == INTERFACE_TRANSACTION) {
            reply?.writeString(InputProtocol.DESCRIPTOR)
            return true
        }
        data.enforceInterface(InputProtocol.DESCRIPTOR)
        val out = reply ?: return true
        when (code) {
            InputProtocol.TRANSACTION_START_UHID -> {
                val descriptor = data.createByteArray() ?: ByteArray(0)
                val libraryPath = data.readString().orEmpty()
                val result = startUhid(descriptor, libraryPath)
                out.writeNoException()
                out.writeInt(result)
            }
            InputProtocol.TRANSACTION_SEND_UHID_REPORT -> {
                val report = data.createByteArray() ?: ByteArray(0)
                out.writeNoException()
                out.writeInt(sendUhidReport(report))
            }
            InputProtocol.TRANSACTION_START_UINPUT -> {
                val libraryPath = data.readString().orEmpty()
                out.writeNoException()
                out.writeInt(startUinput(libraryPath))
            }
            InputProtocol.TRANSACTION_SEND_UINPUT_STATE -> {
                val buttons = data.readInt()
                val x = data.readInt()
                val y = data.readInt()
                val z = data.readInt()
                val rx = data.readInt()
                val ry = data.readInt()
                val rz = data.readInt()
                val hat = data.readInt()
                out.writeNoException()
                out.writeInt(sendUinputState(buttons, x, y, z, rx, ry, rz, hat))
            }
            InputProtocol.TRANSACTION_STOP -> {
                stopDevices()
                out.writeNoException()
            }
            else -> return super.onTransact(code, data, reply, flags)
        }
        return true
    }

    @Synchronized
    private fun startUhid(descriptor: ByteArray, libraryPath: String): Int {
        stopDevices()
        NativeUhid.load(libraryPath)?.let {
            Log.e(TAG, "native bridge load failed: $it")
            return -1
        }
        val fd = NativeUhid.openUhid()
        if (fd < 0) {
            Log.w(TAG, "/dev/uhid open failed: $fd")
            return fd
        }
        val created = NativeUhid.createUhid(
            fd,
            descriptor,
            NAME,
            PHYS,
            UNIQ,
            Xbox360HidDescriptor.BUS_USB,
            Xbox360HidDescriptor.VENDOR_ID,
            Xbox360HidDescriptor.PRODUCT_ID,
            VERSION
        )
        if (created != 0) {
            NativeUhid.destroy(fd)
            Log.w(TAG, "UHID_CREATE2 failed: $created")
            return created
        }
        uhidFd = fd
        if (!waitForStart(fd)) Log.w(TAG, "UHID_START not observed; continuing")
        return 0
    }

    @Synchronized
    private fun sendUhidReport(report: ByteArray): Int {
        val fd = uhidFd
        if (fd < 0) return -1
        return NativeUhid.writeUhidReport(fd, report)
    }

    @Synchronized
    private fun startUinput(libraryPath: String): Int {
        stopDevices()
        NativeUhid.load(libraryPath)?.let {
            Log.e(TAG, "native bridge load failed: $it")
            return -1
        }
        val fd = NativeUhid.openUinput()
        if (fd < 0) {
            Log.w(TAG, "/dev/uinput open failed: $fd")
            return fd
        }
        val created = NativeUhid.createUinput(fd)
        if (created != 0) {
            NativeUhid.destroy(fd)
            Log.w(TAG, "uinput create failed: $created")
            return created
        }
        uinputFd = fd
        return 0
    }

    @Synchronized
    private fun sendUinputState(
        buttons: Int,
        x: Int,
        y: Int,
        z: Int,
        rx: Int,
        ry: Int,
        rz: Int,
        hat: Int
    ): Int {
        val fd = uinputFd
        if (fd < 0) return -1
        return NativeUhid.writeUinputState(fd, buttons, x, y, z, rx, ry, rz, hat)
    }

    private fun waitForStart(fd: Int): Boolean {
        val buffer = ByteArray(UHID_EVENT_SIZE)
        val deadline = SystemClock.uptimeMillis() + START_TIMEOUT_MS
        while (SystemClock.uptimeMillis() < deadline) {
            val remaining = (deadline - SystemClock.uptimeMillis()).toInt().coerceAtLeast(1)
            val type = NativeUhid.readEvent(fd, buffer, remaining)
            if (type == UHID_START) return true
            if (type < 0) return false
        }
        return false
    }

    @Synchronized
    private fun stopDevices() {
        if (uhidFd >= 0) {
            NativeUhid.destroy(uhidFd)
            uhidFd = -1
        }
        if (uinputFd >= 0) {
            NativeUhid.destroy(uinputFd)
            uinputFd = -1
        }
    }

    private companion object {
        const val TAG = "SixLinkUserService"
        const val NAME = "SixLink Virtual Gamepad"
        const val PHYS = "sixlink/gamepad0"
        const val UNIQ = "sixlink-045e-028e"
        const val VERSION = 0x0110
        const val UHID_START = 2
        const val UHID_EVENT_SIZE = 4380
        const val START_TIMEOUT_MS = 500L
    }
}
