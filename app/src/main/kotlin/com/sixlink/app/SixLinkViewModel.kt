package com.sixlink.app

import android.app.Application
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sixlink.core.model.BridgeDiscoveryList
import com.sixlink.core.model.DiscoveredBridge
import com.sixlink.core.model.Ds3Buttons
import com.sixlink.core.model.Ds3Calibration
import com.sixlink.core.model.Ds3State
import com.sixlink.core.model.SixLinkRelayProtocol
import com.sixlink.core.model.Xbox360HidDescriptor
import com.sixlink.shizuku.GamepadState
import com.sixlink.shizuku.InputService
import com.sixlink.shizuku.ShizukuAvailability
import com.sixlink.shizuku.ShizukuInputManager
import com.sixlink.shizuku.UhidController
import com.sixlink.usb.ds3.Ds3MacAddress
import com.sixlink.usb.ds3.Ds3MacInfo
import com.sixlink.usb.ds3.Ds3UsbRepository
import com.sixlink.usb.ds3.Ds3UsbState
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SixLinkUiState(
    val shizuku: ShizukuAvailability = ShizukuAvailability.NOT_INSTALLED,
    val usb: Ds3UsbState = Ds3UsbState.Idle,
    val gamepad: GamepadState = GamepadState.Stopped,
    /** Set only after InputManager reports a 045E:028E device. */
    val verified: Boolean = false,
    val live: Ds3State? = null,
    val reportHz: Int = 0,
    val deviceFingerprint: String? = null,
    val inputDeviceInfo: String? = null,
    val macInfo: Ds3MacInfo? = null,
    val deadzone: Float = 0.12f,
    val triggerCurve: Float = 1f,
    val syntheticBusy: Boolean = false,
    val bridgeRunning: Boolean = false,
    val wifiRelayActive: Boolean = false,
    val wifiIp: String? = null,
    val relaySenderIp: String? = null,
    val relayHz: Int = 0,
    val relayPort: Int = SixLinkRelayProtocol.DEFAULT_PORT,
    val scanningBridges: Boolean = false,
    val bridges: List<DiscoveredBridge> = emptyList(),
    val message: String? = null
)

class SixLinkViewModel(application: Application) : AndroidViewModel(application) {
    private val manager = ShizukuInputManager(application)
    private val usb = Ds3UsbRepository(application)
    private val pcRelay = PcRelayReceiver()
    private val bridgeScanner = BridgeBleScanner(application)
    private val prefs = application.getSharedPreferences("sixlink", Application.MODE_PRIVATE)

    private var calibration = Ds3Calibration(
        deadzone = prefs.getFloat(KEY_DEADZONE, 0.12f),
        triggerCurve = prefs.getFloat(KEY_TRIGGER_CURVE, 1f)
    )

    private val _ui = MutableStateFlow(
        SixLinkUiState(
            shizuku = manager.availability(),
            deadzone = calibration.deadzone,
            triggerCurve = calibration.triggerCurve,
            wifiIp = PcRelayReceiver.findWifiIpv4Address()
        )
    )
    val ui: StateFlow<SixLinkUiState> = _ui.asStateFlow()

    private val controller = MutableStateFlow<UhidController?>(null)
    private var verifyJob: Job? = null
    private var rateJob: Job? = null
    private var pulseJob: Job? = null
    private var scanTimeoutJob: Job? = null

    @Volatile
    private var pulseActive = false
    private var reportCount = 0

    private val libraryPath: String
        get() = File(
            getApplication<Application>().applicationInfo.nativeLibraryDir,
            "libuhid_bridge.so"
        ).absolutePath

    init {
        viewModelScope.launch {
            usb.state.collect { state ->
                _ui.update {
                    it.copy(
                        usb = state,
                        message = if (state is Ds3UsbState.Failed) state.reason else it.message
                    )
                }
            }
        }
        viewModelScope.launch {
            usb.reports.collect { report ->
                reportCount++
                _ui.update { it.copy(live = report) }
                if (!pulseActive) controller.value?.send(report)
            }
        }
        viewModelScope.launch {
            pcRelay.status.collect { relay ->
                _ui.update {
                    it.copy(
                        wifiRelayActive = relay.active,
                        relaySenderIp = relay.senderIp,
                        relayHz = relay.packetHz,
                        message = relay.error ?: it.message
                    )
                }
                syncBridgeService()
            }
        }
        viewModelScope.launch {
            pcRelay.states.collect { report ->
                if (_ui.value.usb !is Ds3UsbState.Streaming) {
                    _ui.update { it.copy(live = report) }
                }
                if (!pulseActive) controller.value?.send(report)
            }
        }
        rateJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _ui.update { it.copy(reportHz = reportCount) }
                reportCount = 0
            }
        }
    }

    fun refresh() {
        _ui.update { it.copy(shizuku = manager.availability()) }
    }

    fun requestShizukuPermission() {
        manager.ensurePermission()
        refresh()
        _ui.update { it.copy(message = "Answer the Shizuku prompt, then press Start") }
    }

    fun start() {
        refresh()
        when (_ui.value.shizuku) {
            ShizukuAvailability.NOT_INSTALLED ->
                _ui.update { it.copy(message = "Shizuku is not installed") }
            ShizukuAvailability.NOT_RUNNING ->
                _ui.update { it.copy(message = "Start the Shizuku service, then press Start") }
            ShizukuAvailability.PERMISSION_REQUIRED -> {
                requestShizukuPermission()
                return
            }
            ShizukuAvailability.READY -> Unit
        }

        val existing = manager.currentService()
        if (existing != null) {
            startGamepad(existing)
            return
        }

        manager.onConnected = { service ->
            if (service == null) {
                _ui.update { it.copy(message = "Shizuku user service disconnected") }
            } else {
                startGamepad(service)
            }
        }
        manager.connect()
        _ui.update { it.copy(message = "Binding Shizuku user service…") }
    }

    fun stop() {
        pulseJob?.cancel()
        pulseJob = null
        pulseActive = false
        controller.value?.stop()
        controller.value = null
        verifyJob?.cancel()
        usb.stop()
        pcRelay.stop()
        syncBridgeService(forceStop = true)
        _ui.update {
            it.copy(
                gamepad = GamepadState.Stopped,
                verified = false,
                live = null,
                reportHz = 0,
                wifiRelayActive = false,
                relaySenderIp = null,
                relayHz = 0,
                inputDeviceInfo = null,
                syntheticBusy = false,
                bridgeRunning = false
            )
        }
    }

    fun requestUsbPermission() {
        val device = usb.findDevice() ?: return
        usb.requestPermission(device)
    }

    /** Called for USB attach, detach and permission broadcasts. */
    fun onUsbChanged() {
        val device = usb.findDevice()
        if (device == null) {
            usb.stop()
            _ui.update {
                it.copy(
                    deviceFingerprint = null,
                    live = if (it.wifiRelayActive) it.live else null,
                    reportHz = 0
                )
            }
            syncBridgeService()
            return
        }

        _ui.update {
            it.copy(deviceFingerprint = "${device.productName ?: "DualShock 3"} (054C:0268)")
        }

        syncBridgeService()

        if (controller.value != null || !usb.hasPermission(device)) {
            usb.connect(device)
        }
    }

    fun startWifiRelay() {
        refreshWifiIp()
        if (pcRelay.start()) {
            syncBridgeService()
            val ip = _ui.value.wifiIp ?: "<phone-ip>"
            _ui.update {
                it.copy(
                    wifiRelayActive = true,
                    message = "Wi-Fi Relay listening on $ip:${SixLinkRelayProtocol.DEFAULT_PORT}"
                )
            }
        }
    }

    fun stopWifiRelay() {
        pcRelay.stop()
        syncBridgeService()
        _ui.update {
            it.copy(
                wifiRelayActive = false,
                relaySenderIp = null,
                relayHz = 0,
                live = if (it.usb is Ds3UsbState.Streaming) it.live else null
            )
        }
    }

    fun refreshWifiIp() {
        _ui.update { it.copy(wifiIp = PcRelayReceiver.findWifiIpv4Address()) }
    }

    private fun syncBridgeService(forceStop: Boolean = false) {
        val device = usb.findDevice()
        val usbReady = device != null && usb.hasPermission(device)
        val shouldRun = !forceStop && (usbReady || _ui.value.wifiRelayActive)
        val running = if (shouldRun) {
            SixLinkBridgeService.start(getApplication())
        } else {
            SixLinkBridgeService.stop(getApplication())
            false
        }
        _ui.update { it.copy(bridgeRunning = running) }
    }

    fun onShizukuPermissionResult() {
        refresh()
        when (_ui.value.shizuku) {
            ShizukuAvailability.READY -> start()
            ShizukuAvailability.PERMISSION_REQUIRED ->
                _ui.update { it.copy(message = "Shizuku permission was denied") }
            else -> Unit
        }
    }

    fun setDeadzone(value: Float) {
        calibration = calibration.copy(deadzone = value)
        prefs.edit().putFloat(KEY_DEADZONE, value).apply()
        controller.value?.setCalibration(calibration)
        _ui.update { it.copy(deadzone = value) }
    }

    fun setTriggerCurve(value: Float) {
        calibration = calibration.copy(triggerCurve = value)
        prefs.edit().putFloat(KEY_TRIGGER_CURVE, value).apply()
        controller.value?.setCalibration(calibration)
        _ui.update { it.copy(triggerCurve = value) }
    }

    /** Injects a visible, self-contained sequence through the live virtual pad. */
    fun runSyntheticPulse() {
        val active = controller.value ?: return
        if (!_ui.value.verified || _ui.value.syntheticBusy) return

        pulseJob = viewModelScope.launch {
            pulseActive = true
            _ui.update { it.copy(syntheticBusy = true, message = "Synthetic pulse running") }
            try {
                fun emit(state: Ds3State) {
                    active.send(state)
                    _ui.update { it.copy(live = state) }
                }

                emit(pad())
                delay(150)
                emit(pad(Ds3Buttons(cross = true)))
                delay(180)
                emit(pad())
                delay(180)
                emit(pad(Ds3Buttons(square = true)))
                delay(180)
                emit(pad())
                delay(180)
                for (value in 0..0xFF step 16) {
                    emit(pad(leftX = value))
                    delay(20)
                }
                for (value in 0xFF downTo 0 step 16) {
                    emit(pad(leftX = value))
                    delay(20)
                }
                emit(pad())
                delay(120)
                for (value in 0..0xFF step 16) {
                    emit(pad(r2 = value))
                    delay(20)
                }
                emit(pad())
                delay(120)
                _ui.update { it.copy(message = "Synthetic pulse complete") }
            } finally {
                pulseActive = false
                _ui.update { it.copy(syntheticBusy = false) }
            }
        }
    }

    fun readMacs() {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { usb.readMacInfo() }
            _ui.update {
                it.copy(
                    macInfo = info,
                    message = if (info == null) {
                        "No permitted DualShock 3 USB connection to read 0xF2/0xF5"
                    } else {
                        it.message
                    }
                )
            }
        }
    }

    fun pairHostMac(text: String) {
        val mac = Ds3MacAddress.parse(text)
        if (mac == null) {
            _ui.update { it.copy(message = "Invalid MAC address") }
            return
        }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { usb.writeHostMac(mac) }
            _ui.update {
                it.copy(
                    message = if (ok) {
                        "0xF5 wrote ${Ds3MacAddress.format(mac)} and read it back"
                    } else {
                        "0xF5 write or read-back failed"
                    }
                )
            }
            if (ok) readMacs()
        }
    }

    fun hasBlePermissions(): Boolean = bridgeScanner.hasPermissions()

    fun requiredBlePermissions(): Array<String> = bridgeScanner.requiredPermissions()

    fun onBlePermissionDenied() {
        _ui.update {
            it.copy(
                scanningBridges = false,
                message = "Bluetooth scan permission is needed to discover ESP32 bridges"
            )
        }
    }

    fun startBridgeScan() {
        scanTimeoutJob?.cancel()
        val started = bridgeScanner.start(
            onBridgeFound = { discovered ->
                _ui.update { state ->
                    state.copy(bridges = BridgeDiscoveryList.upsert(state.bridges, discovered))
                }
            },
            onError = { err ->
                scanTimeoutJob?.cancel()
                _ui.update { it.copy(scanningBridges = false, message = err) }
            }
        )
        if (!started) {
            _ui.update { it.copy(scanningBridges = false) }
            return
        }
        _ui.update {
            it.copy(
                scanningBridges = true,
                message = "Scanning for SixLink ESP32 BLE bridges…"
            )
        }
        scanTimeoutJob = viewModelScope.launch {
            delay(BLE_SCAN_WINDOW_MS)
            stopBridgeScan()
        }
    }

    fun stopBridgeScan() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        bridgeScanner.stop()
        _ui.update { it.copy(scanningBridges = false) }
    }

    fun diagnosticReport(): String {
        val state = _ui.value
        val input = state.inputDeviceInfo ?: "045E:028E not present"
        val usbLabel = when (val usb = state.usb) {
            Ds3UsbState.Idle -> "idle"
            is Ds3UsbState.PermissionRequired -> "permission required (${usb.deviceName})"
            Ds3UsbState.Unsupported -> "unsupported device"
            Ds3UsbState.Waking -> "waking"
            is Ds3UsbState.Streaming -> "streaming (${usb.deviceName})"
            is Ds3UsbState.Failed -> "failed: ${usb.reason}"
        }
        val gamepadLabel = when (val gamepad = state.gamepad) {
            GamepadState.Stopped -> "stopped"
            is GamepadState.Active -> "active via ${gamepad.mode}"
            is GamepadState.Failed -> "failed: ${gamepad.reason}"
        }
        return buildString {
            appendLine("SixLink diagnostics")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Shizuku: ${state.shizuku}")
            appendLine("USB: $usbLabel")
            appendLine("Foreground bridge: ${if (state.bridgeRunning) "running" else "stopped"}")
            appendLine("Wi-Fi relay: ${if (state.wifiRelayActive) "listening (${state.wifiIp ?: "no-ip"}:${state.relayPort}, sender=${state.relaySenderIp ?: "none"}, ${state.relayHz} Hz)" else "stopped"}")
            appendLine("Virtual gamepad: $gamepadLabel")
            appendLine("InputManager verified: ${state.verified}")
            appendLine("InputManager device: $input")
            appendLine("Battery raw: ${state.live?.batteryRaw?.let { "0x%02X".format(it) } ?: "n/a"}")
            appendLine("Report rate: ${state.reportHz} Hz")
            appendLine("Deadzone: ${"%.2f".format(state.deadzone)}")
            appendLine("Trigger curve: ${"%.2f".format(state.triggerCurve)}")
            append("DS3 MAC: ${state.macInfo?.deviceMac ?: "unknown"}")
            append(" | host MAC: ${state.macInfo?.hostMac ?: "unknown"}")
        }
    }

    private fun startGamepad(service: InputService) {
        val controller = UhidController(service, calibration)
        this.controller.value = controller
        val result = controller.start(libraryPath)
        _ui.update {
            it.copy(
                gamepad = result,
                message = when (result) {
                    is GamepadState.Active -> "Virtual gamepad requested (${result.mode.name})"
                    is GamepadState.Failed -> result.reason
                    GamepadState.Stopped -> it.message
                }
            )
        }
        if (result is GamepadState.Active) {
            startVerify(controller)
            onUsbChanged()
        }
    }

    private fun startVerify(active: UhidController) {
        if (verifyJob?.isActive == true) return
        verifyJob = viewModelScope.launch {
            while (controller.value === active && active.state.value is GamepadState.Active) {
                val device = xboxDevice()
                _ui.update {
                    it.copy(
                        verified = device != null,
                        inputDeviceInfo = device?.let { info ->
                            "${info.name} | descriptor=${info.descriptor} | sources=0x%08X".format(info.sources)
                        }
                    )
                }
                delay(1000)
            }
        }
    }

    private fun xboxDevice(): InputDevice? {
        val inputManager = getApplication<Application>().getSystemService(InputManager::class.java)
        for (id in inputManager.inputDeviceIds) {
            val device = inputManager.getInputDevice(id) ?: continue
            if (device.vendorId == Xbox360HidDescriptor.VENDOR_ID &&
                device.productId == Xbox360HidDescriptor.PRODUCT_ID
            ) {
                return device
            }
        }
        return null
    }

    private fun pad(
        buttons: Ds3Buttons = Ds3Buttons(),
        leftX: Int = 0x7F,
        leftY: Int = 0x7F,
        rightX: Int = 0x7F,
        rightY: Int = 0x7F,
        l2: Int = 0,
        r2: Int = 0
    ) = Ds3State(
        buttons = buttons,
        leftX = leftX,
        leftY = leftY,
        rightX = rightX,
        rightY = rightY,
        l2Pressure = l2,
        r2Pressure = r2,
        pressures = ByteArray(12),
        batteryRaw = 0,
        raw = ByteArray(49)
    )

    override fun onCleared() {
        rateJob?.cancel()
        stopBridgeScan()
        stop()
        manager.onConnected = null
        manager.disconnect()
        pcRelay.close()
        usb.close()
    }

    private companion object {
        const val KEY_DEADZONE = "deadzone"
        const val KEY_TRIGGER_CURVE = "trigger_curve"
        const val BLE_SCAN_WINDOW_MS = 15_000L
    }
}
