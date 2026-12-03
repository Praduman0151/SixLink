package com.sixlink.shizuku

import android.os.IBinder
import android.os.Parcel
import android.util.Log

/**
 * Client half of [InputProtocol]. One instance wraps one live binder; it does not
 * own the binding. All calls are synchronous Binder transactions.
 */
class InputServiceClient(private val binder: IBinder) : InputService {

    init {
        runCatching { binder.linkToDeath({ Log.w(TAG, "user service binder died") }, 0) }
    }

    fun isAlive(): Boolean = binder.pingBinder()

    override fun startUhid(descriptor: ByteArray, libraryPath: String): Int =
        transact(InputProtocol.TRANSACTION_START_UHID) {
            writeByteArray(descriptor)
            writeString(libraryPath)
        }

    override fun sendUhidReport(report: ByteArray): Int =
        transact(InputProtocol.TRANSACTION_SEND_UHID_REPORT) {
            writeByteArray(report)
        }

    override fun startUinput(libraryPath: String): Int =
        transact(InputProtocol.TRANSACTION_START_UINPUT) {
            writeString(libraryPath)
        }

    override fun sendUinputState(
        buttons: Int,
        x: Int,
        y: Int,
        z: Int,
        rx: Int,
        ry: Int,
        rz: Int,
        hat: Int
    ): Int = transact(InputProtocol.TRANSACTION_SEND_UINPUT_STATE) {
        writeInt(buttons)
        writeInt(x)
        writeInt(y)
        writeInt(z)
        writeInt(rx)
        writeInt(ry)
        writeInt(rz)
        writeInt(hat)
    }

    override fun stop() {
        transact(InputProtocol.TRANSACTION_STOP) {}
    }

    private inline fun transact(code: Int, writeArgs: Parcel.() -> Unit): Int {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(InputProtocol.DESCRIPTOR)
            writeArgs(data)
            binder.transact(code, data, reply, 0)
            reply.readException()
            if (code == InputProtocol.TRANSACTION_STOP) 0 else reply.readInt()
        } catch (e: Exception) {
            Log.w(TAG, "transaction $code failed", e)
            -1
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    private companion object {
        const val TAG = "InputServiceClient"
    }
}
