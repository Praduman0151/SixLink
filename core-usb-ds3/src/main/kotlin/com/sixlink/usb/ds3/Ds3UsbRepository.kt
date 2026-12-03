package com.sixlink.usb.ds3

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.util.Log
import com.sixlink.core.model.Ds3EndpointResolver
import com.sixlink.core.model.Ds3Quirk
import com.sixlink.core.model.Ds3QuirkDetector
import com.sixlink.core.model.Ds3ReportParser
import com.sixlink.core.model.Ds3State
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface Ds3UsbState {
    data object Idle : Ds3UsbState
    data class PermissionRequired(val deviceName: String) : Ds3UsbState
    data object Unsupported : Ds3UsbState
    data object Waking : Ds3UsbState
    data class Streaming(val deviceName: String) : Ds3UsbState
    data class Failed(val reason: String) : Ds3UsbState
}

data class Ds3MacInfo(val deviceMac: String?, val hostMac: String?)

class Ds3UsbRepository(context: Context) {
    private val appContext = context.applicationContext
    private val usbManager = appContext.getSystemService(UsbManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<Ds3UsbState>(Ds3UsbState.Idle)
    val state: StateFlow<Ds3UsbState> = _state.asStateFlow()

    private val _reports = MutableSharedFlow<Ds3State>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val reports: SharedFlow<Ds3State> = _reports.asSharedFlow()

    @Volatile
    private var transport: Ds3UsbTransport? = null
    private var readJob: Job? = null

    fun findDevice(): UsbDevice? =
        usbManager.deviceList.values.firstOrNull { Ds3UsbDevice.looksLikeDs3(it) }

    fun hasPermission(device: UsbDevice): Boolean = usbManager.hasPermission(device)

    fun requestPermission(device: UsbDevice) {
        usbManager.requestPermission(device, Ds3UsbPermission.pendingIntent(appContext))
    }

    fun connect(device: UsbDevice) {
        stopInternal(updateState = false)
        if (!usbManager.hasPermission(device)) {
            _state.value = Ds3UsbState.PermissionRequired(device.productName ?: "DualShock 3")
            return
        }

        _state.value = Ds3UsbState.Waking
        readJob = scope.launch {
            val fingerprint = Ds3UsbDevice.fingerprint(device)
            val plan = Ds3EndpointResolver.resolve(fingerprint)
            val quirk = Ds3QuirkDetector.detect(fingerprint)
            if (plan == null) {
                _state.value = Ds3UsbState.Unsupported
                return@launch
            }

            val connection = usbManager.openDevice(device)
            if (connection == null) {
                _state.value = Ds3UsbState.Failed("openDevice() failed")
                return@launch
            }
            val opened = Ds3UsbTransport.open(connection, device, plan)
            if (opened == null) {
                connection.close()
                _state.value = Ds3UsbState.Unsupported
                return@launch
            }

            transport = opened
            if (!opened.wake()) {
                opened.close()
                transport = null
                _state.value = Ds3UsbState.Failed("0xF2 GET wake failed")
                return@launch
            }
            Log.i(TAG, "streaming from ${fingerprint.product} quirk=$quirk USB")

            _state.value = Ds3UsbState.Streaming(fingerprint.product ?: "DualShock 3")
            while (isActive) {
                val report = opened.read() ?: continue
                val parsed = Ds3ReportParser.parse(report) ?: continue
                _reports.emit(parsed)
            }
        }
    }

    fun stop() = stopInternal(updateState = true)

    /** Reads F2 (controller MAC) and F5 (paired host MAC) without disturbing an active stream. */
    fun readMacInfo(): Ds3MacInfo? = withTransport { Ds3MacInfo(it.deviceMac(), it.hostMac()) }

    /** Writes F5, then reads it back before reporting success. */
    fun writeHostMac(hostMac: ByteArray): Boolean =
        withTransport { it.pairHostMac(hostMac) } ?: false

    fun close() {
        stop()
        scope.cancel()
    }

    private fun stopInternal(updateState: Boolean) {
        readJob?.cancel()
        readJob = null
        transport?.close()
        transport = null
        if (updateState) {
            _state.value = Ds3UsbState.Idle
        }
    }

    /** Reuses the live streaming transport, or opens a temporary one for a paused controller. */
    private fun <T> withTransport(block: (Ds3UsbTransport) -> T): T? {
        val live = transport
        if (live != null) return block(live)

        val device = findDevice() ?: return null
        if (!usbManager.hasPermission(device)) return null
        val connection = usbManager.openDevice(device) ?: return null
        try {
            val plan = Ds3EndpointResolver.resolve(Ds3UsbDevice.fingerprint(device)) ?: return null
            val opened = Ds3UsbTransport.open(connection, device, plan) ?: return null
            try {
                return block(opened)
            } finally {
                opened.close()
            }
        } finally {
            runCatching { connection.close() }
        }
    }

    private companion object {
        const val TAG = "Ds3UsbRepository"
    }
}
