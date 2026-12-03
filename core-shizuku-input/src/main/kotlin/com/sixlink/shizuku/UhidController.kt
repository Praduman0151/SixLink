package com.sixlink.shizuku

import com.sixlink.core.model.Ds3Calibration
import com.sixlink.core.model.Ds3State
import com.sixlink.core.model.Xbox360HidDescriptor
import com.sixlink.core.model.Xbox360ReportDecoder
import com.sixlink.core.model.Xbox360ReportEncoder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small surface the Binder client and the unit-test fake both implement. */
interface InputService {
    fun startUhid(descriptor: ByteArray, libraryPath: String): Int
    fun sendUhidReport(report: ByteArray): Int
    fun startUinput(libraryPath: String): Int
    fun sendUinputState(buttons: Int, x: Int, y: Int, z: Int, rx: Int, ry: Int, rz: Int, hat: Int): Int
    fun stop()
}

object InputProtocol {
    const val DESCRIPTOR = "com.sixlink.shizuku.IInputService"
    const val TRANSACTION_START_UHID = 1
    const val TRANSACTION_SEND_UHID_REPORT = 2
    const val TRANSACTION_START_UINPUT = 3
    const val TRANSACTION_SEND_UINPUT_STATE = 4
    const val TRANSACTION_STOP = 5
}

enum class GamepadMode { UHID, UINPUT }

sealed interface GamepadState {
    data object Stopped : GamepadState
    data class Active(val mode: GamepadMode) : GamepadState
    data class Failed(val reason: String) : GamepadState
}

/**
 * Owns the remote virtual-device lifecycle. UHID is preferred because it creates
 * a real HID device (VID/PID 045E:028E); uinput is the fallback when /dev/uhid
 * is blocked.
 */
class UhidController(private val service: InputService, private var calibration: Ds3Calibration = Ds3Calibration()) {
    private val _state = MutableStateFlow<GamepadState>(GamepadState.Stopped)
    val state: StateFlow<GamepadState> = _state.asStateFlow()

    fun setCalibration(value: Ds3Calibration) {
        calibration = value
    }

    @Volatile
    private var mode: GamepadMode? = null

    fun start(libraryPath: String): GamepadState {
        service.stop()
        mode = null

        val uhid = service.startUhid(Xbox360HidDescriptor.bytes, libraryPath)
        if (uhid == 0) return activate(GamepadMode.UHID)

        val uinput = service.startUinput(libraryPath)
        if (uinput == 0) return activate(GamepadMode.UINPUT)

        val failed = GamepadState.Failed("UHID start failed ($uhid); uinput start failed ($uinput)")
        _state.value = failed
        return failed
    }

    fun send(state: Ds3State): Boolean {
        val report = Xbox360ReportEncoder.encode(state, calibration)
        return when (mode) {
            GamepadMode.UHID -> service.sendUhidReport(report) == 0
            GamepadMode.UINPUT -> {
                val decoded = Xbox360ReportDecoder.decode(report) ?: return false
                service.sendUinputState(
                    buttons = decoded.buttons,
                    x = axisByte(decoded.leftX),
                    y = axisByte(decoded.leftY),
                    z = decoded.l2,
                    rx = axisByte(decoded.rightX),
                    ry = axisByte(decoded.rightY),
                    rz = decoded.r2,
                    hat = decoded.hat
                ) == 0
            }
            null -> false
        }
    }

    fun stop() {
        mode = null
        service.stop()
        _state.value = GamepadState.Stopped
    }

    private fun activate(mode: GamepadMode): GamepadState {
        this.mode = mode
        val active = GamepadState.Active(mode)
        _state.value = active
        return active
    }

    private fun axisByte(signedShort: Int): Int = ((signedShort shr 8) + 128).coerceIn(0, 255)
}
