package com.sixlink.app

import android.os.SystemClock
import com.sixlink.core.model.Ds3State
import com.sixlink.core.model.SixLinkRelayProtocol
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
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

data class PcRelayStatus(
    val active: Boolean = false,
    val senderIp: String? = null,
    val packetHz: Int = 0,
    val error: String? = null
)

class PcRelayReceiver(
    private val port: Int = SixLinkRelayProtocol.DEFAULT_PORT
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(PcRelayStatus())
    val status: StateFlow<PcRelayStatus> = _status.asStateFlow()

    private val _states = MutableSharedFlow<Ds3State>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val states: SharedFlow<Ds3State> = _states.asSharedFlow()

    @Volatile
    private var socket: DatagramSocket? = null
    private var rxJob: Job? = null

    fun start(): Boolean {
        stop()
        val opened = try {
            DatagramSocket(null).apply {
                reuseAddress = true
                soTimeout = SOCKET_TIMEOUT_MS
                bind(InetSocketAddress(port))
            }
        } catch (e: Exception) {
            _status.value = PcRelayStatus(active = false, error = "UDP port $port error: ${e.message}")
            return false
        }

        socket = opened
        _status.value = PcRelayStatus(active = true)

        rxJob = scope.launch {
            val buf = ByteArray(64)
            val dgram = DatagramPacket(buf, buf.size)
            var lastSeq = -1L
            var lastPacketAtMs = 0L
            var windowStartMs = SystemClock.elapsedRealtime()
            var windowCount = 0
            var failsafeSent = true

            while (isActive) {
                try {
                    opened.receive(dgram)
                    val parsed = SixLinkRelayProtocol.parse(dgram.data, dgram.length)
                    if (parsed != null && SixLinkRelayProtocol.isNewerSequence(parsed.sequence, lastSeq)) {
                        lastSeq = parsed.sequence
                        lastPacketAtMs = SystemClock.elapsedRealtime()
                        failsafeSent = false
                        windowCount++
                        _states.emit(parsed.state)

                        val sender = dgram.address?.hostAddress
                        val now = lastPacketAtMs
                        if (now - windowStartMs >= 1000L) {
                            _status.value = PcRelayStatus(
                                active = true,
                                senderIp = sender,
                                packetHz = windowCount
                            )
                            windowCount = 0
                            windowStartMs = now
                        } else if (_status.value.senderIp != sender) {
                            _status.value = _status.value.copy(senderIp = sender)
                        }
                    }
                } catch (_: SocketTimeoutException) {
                    val now = SystemClock.elapsedRealtime()
                    if (!failsafeSent && lastPacketAtMs > 0L && now - lastPacketAtMs >= FAILSAFE_TIMEOUT_MS) {
                        // Dead-man failsafe: release stuck buttons/axes and allow restarted senders.
                        _states.emit(SixLinkRelayProtocol.neutralState())
                        failsafeSent = true
                        lastSeq = -1L
                        windowCount = 0
                        windowStartMs = now
                        _status.value = PcRelayStatus(active = true, senderIp = null, packetHz = 0)
                    } else if (now - windowStartMs >= 1000L) {
                        _status.value = _status.value.copy(packetHz = windowCount)
                        windowCount = 0
                        windowStartMs = now
                    }
                } catch (e: Exception) {
                    if (isActive) {
                        _status.value = PcRelayStatus(active = false, error = e.message)
                    }
                    break
                }
            }
        }
        return true
    }

    fun stop() {
        rxJob?.cancel()
        rxJob = null
        runCatching { socket?.close() }
        socket = null
        if (_status.value.active) {
            _states.tryEmit(SixLinkRelayProtocol.neutralState())
        }
        _status.value = PcRelayStatus(active = false)
    }

    fun close() {
        stop()
        scope.cancel()
    }

    companion object {
        private const val SOCKET_TIMEOUT_MS = 250
        private const val FAILSAFE_TIMEOUT_MS = 1500L

        fun findWifiIpv4Address(): String? = runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = interfaces
                .filter { iface -> iface.isUp && !iface.isLoopback }
                .flatMap { iface ->
                    iface.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .filter { addr -> !addr.isLoopbackAddress && !addr.isLinkLocalAddress }
                        .map { addr -> iface.name.lowercase() to addr.hostAddress }
                }
            candidates.firstOrNull { (name, _) ->
                name.startsWith("wlan") || name.startsWith("wifi")
            }?.second ?: candidates.firstOrNull()?.second
        }.getOrNull()
    }
}
